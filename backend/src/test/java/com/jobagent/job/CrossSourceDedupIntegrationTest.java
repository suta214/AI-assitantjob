package com.jobagent.job;

import com.jobagent.job.connector.JobConnector;
import com.jobagent.job.connector.RawJob;
import com.jobagent.job.connector.SearchQuery;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** T16 : la meme offre publiee sur deux sites (URL differentes) n'est enregistree qu'une fois. */
@SpringBootTest
@ActiveProfiles("test")
class CrossSourceDedupIntegrationTest {
    @Autowired SourceRepository sources;
    @Autowired JobOfferRepository jobs;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    @Test
    void meme_intitule_et_meme_entreprise_sur_deux_sources() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        JobConnector fake = new JobConnector() {
            public boolean supports(Source s) { return true; }
            public List<RawJob> fetch(Source s, SearchQuery q) {
                return List.of(new RawJob(s.getName() + "-" + tag, "https://" + s.getName().toLowerCase().replaceAll("\\W", "")
                        + ".example.com/offre/" + tag, "Data Analyst " + tag + " (fictif)", "Entreprise Fictive " + tag,
                        "Berlin", "<p>Offre fictive</p>", false, null, Instant.now(), null));
            }
        };
        long enabled = sources.findByEnabledTrueAndTypeNot(SourceType.MANUAL).size();
        assertThat(enabled).as("au moins deux sources actives").isGreaterThanOrEqualTo(2);
        var result = new CollectionService(sources, jobs, List.of(fake), tx).collect(new SearchQuery(List.of("data"), 10));
        assertThat(result.created()).isEqualTo(1);
        assertThat(result.duplicates()).isEqualTo(enabled - 1);
        assertThat(result.jobIds()).containsOnly(result.jobIds().get(0));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM app.job_offers WHERE title = ?", Long.class,
                "Data Analyst " + tag + " (fictif)")).isEqualTo(1L);
    }
}
