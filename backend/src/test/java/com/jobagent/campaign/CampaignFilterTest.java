package com.jobagent.campaign;

import com.jobagent.campaign.CampaignCriteria.Geo;
import com.jobagent.job.ContractType;
import com.jobagent.job.JobOffer;
import com.jobagent.job.RemoteType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CampaignFilterTest {
    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    private static JobOffer job(String title, String country, String company, ContractType ct, String desc) {
        JobOffer j = new JobOffer(null, null, title, "https://example.com/" + title.hashCode());
        j.setTitle(title);
        j.setCountry(country);
        j.setCompany(company);
        j.setContractType(ct);
        j.setDescription(desc);
        j.setRemoteType(RemoteType.ONSITE);
        j.setPublishedAt(NOW.minus(2, ChronoUnit.DAYS));
        return j;
    }

    private static CampaignCriteria criteria(List<String> countries, List<String> titles, List<String> skills, List<String> categories,
                                             List<String> excludedKw, List<String> excludedOrgs, Integer days) {
        return new CampaignCriteria(new Geo(false, null, countries, null, null, null, null, null, null), categories, null,
                titles, null, skills, null, null, excludedKw, null, excludedOrgs, null, days, null, null);
    }

    private static String why(CampaignCriteria c, JobOffer j) {
        return CampaignFilter.reject(c, j, "MA", Map.of("MA", "AF", "DE", "EU")::get, NOW).orElse("OK");
    }

    @Test
    void retient_ce_qui_correspond_et_explique_les_rejets() {
        var c = criteria(List.of("DE"), List.of("Développeur Java"), List.of("Spring Boot"), List.of("CDI"),
                List.of("senior"), List.of("Société Exclue"), 7);
        assertThat(why(c, job("Java Entwickler (m/w/d)", "DE", "Acme", ContractType.CDI, "Spring Boot, REST"))).isEqualTo("OK");
        assertThat(why(c, job("Java Developer", "FR", "Acme", ContractType.CDI, "Spring Boot"))).isEqualTo("hors zone");
        assertThat(why(c, job("Senior Java Developer", "DE", "Acme", ContractType.CDI, "Spring Boot"))).startsWith("mot-clé exclu");
        assertThat(why(c, job("Java Developer", "DE", "Société Exclue GmbH", ContractType.CDI, "Spring Boot"))).isEqualTo("organisation exclue");
        assertThat(why(c, job("Java Developer", "DE", "Acme", ContractType.INTERNSHIP, "Spring Boot"))).isEqualTo("catégorie non recherchée");
        assertThat(why(c, job("Koch (m/w/d)", "DE", "Restaurant", ContractType.CDI, "Küche"))).startsWith("sans rapport");
        var old = job("Java Developer", "DE", "Acme", ContractType.CDI, "Spring Boot");
        old.setPublishedAt(NOW.minus(30, ChronoUnit.DAYS));
        assertThat(why(c, old)).startsWith("publiée depuis");
    }

    @Test
    void contrat_inconnu_conserve_et_intitule_en_plusieurs_mots() {
        var c = criteria(List.of(), List.of("Data Analyst"), List.of(), List.of("CDI"), List.of(), List.of(), null);
        assertThat(why(c, job("Analyst, Data & BI", "MA", "X", null, "SQL"))).isEqualTo("OK");
        assertThat(why(c, job("Data Engineer", "MA", "X", null, "Python"))).startsWith("sans rapport");
    }
}
