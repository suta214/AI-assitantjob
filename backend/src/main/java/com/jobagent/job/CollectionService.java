package com.jobagent.job;

import com.jobagent.common.Text;
import com.jobagent.job.connector.JobConnector;
import com.jobagent.job.connector.RawJob;
import com.jobagent.job.connector.SearchQuery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Collecte depuis les sources autorisees et actives : normalisation, dedoublonnage par identifiant source
 * puis par URL canonique, stockage. Une source en erreur n'interrompt pas les autres.
 */
@Service
public class CollectionService {
    public record CollectResult(List<UUID> jobIds, int fetched, int created, int duplicates, List<String> errors) {}

    private static final Logger log = LoggerFactory.getLogger(CollectionService.class);
    private final SourceRepository sources;
    private final JobOfferRepository jobs;
    private final List<JobConnector> connectors;
    private final TransactionTemplate tx;

    public CollectionService(SourceRepository sources, JobOfferRepository jobs, List<JobConnector> connectors,
                             TransactionTemplate tx) {
        this.sources = sources;
        this.jobs = jobs;
        this.connectors = connectors;
        this.tx = tx;
    }

    public CollectResult collect(SearchQuery query) {
        return collect(query, null);
    }

    /** Collecte limitee aux sources actives d une famille d opportunites (toutes si family est nul). */
    public CollectResult collect(SearchQuery query, OpportunityFamily family) {
        List<UUID> ids = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int fetched = 0, created = 0, duplicates = 0;
        for (Source source : sources.findByEnabledTrueAndTypeNot(SourceType.MANUAL)) {
            if (family != null && source.getFamily() != family) continue;
            JobConnector connector = connectors.stream().filter(c -> c.supports(source)).findFirst().orElse(null);
            if (connector == null) {
                errors.add(source.getName() + " : aucun connecteur");
                continue;
            }
            // Une page officielle change peu : relue au plus deux fois par jour, pour menager le quota IA.
            if (source.getType() == SourceType.PAGE && source.getLastError() == null && source.getLastSync() != null
                    && source.getLastSync().isAfter(Instant.now().minus(PAGE_REFRESH))) {
                ids.addAll(jobs.findOpenIdsBySource(source.getId()));
                continue;
            }
            List<RawJob> raws;
            try {
                raws = fetchWithRetry(connector, source, query);
                markSync(source.getId(), null);
            } catch (Exception e) {
                String msg = Text.truncate(e.getClass().getSimpleName() + ": " + e.getMessage(), 400);
                log.warn("Source {} en erreur : {}", source.getName(), msg);
                markSync(source.getId(), msg);
                errors.add(source.getName() + " : " + msg);
                continue;
            }
            fetched += raws.size();
            for (RawJob raw : raws) {
                try {
                    UpsertOutcome o = tx.execute(s -> upsert(source, raw));
                    if (o == null) continue;
                    if (o.created()) created++; else duplicates++;
                    ids.add(o.id());
                } catch (Exception e) {
                    log.debug("Offre ignoree ({}) : {}", source.getName(), e.getMessage());
                }
            }
        }
        return new CollectResult(ids, fetched, created, duplicates, errors);
    }

    static final java.time.Duration PAGE_REFRESH = java.time.Duration.ofHours(12);

    private record UpsertOutcome(UUID id, boolean created) {}

    private UpsertOutcome upsert(Source source, RawJob raw) {
        if (Text.isBlank(raw.url()) || Text.isBlank(raw.title())) return null;
        String externalId = Text.truncate(Text.isBlank(raw.externalId()) ? raw.url() : raw.externalId(), 300);
        var bySource = jobs.findBySourceIdAndExternalId(source.getId(), externalId);
        if (bySource.isPresent()) return new UpsertOutcome(bySource.get().getId(), false);
        String canonical = UrlNormalizer.canonical(raw.url());
        var byUrl = jobs.findPublicByCanonicalUrl(canonical).stream().findFirst();
        if (byUrl.isPresent()) return new UpsertOutcome(byUrl.get().getId(), false);
        if (!Text.isBlank(raw.company())) {
            var same = jobs.findPublicSameOffer(raw.title().trim().toLowerCase(java.util.Locale.ROOT),
                    raw.company().trim().toLowerCase(java.util.Locale.ROOT), Instant.now().minus(java.time.Duration.ofDays(60)));
            if (!same.isEmpty()) return new UpsertOutcome(same.get(0).getId(), false);
        }
        JobOffer j = new JobOffer(sources.getReferenceById(source.getId()), null, externalId, Text.truncate(canonical, 1000));
        OfferNormalizer.fill(j, raw);
        j.setFamily(source.getFamily());
        j.markVerifiedOpen(Instant.now());
        jobs.save(j);
        return new UpsertOutcome(j.getId(), true);
    }

    /** Reprise limitee avec temporisation (2 tentatives supplementaires). */
    private List<RawJob> fetchWithRetry(JobConnector c, Source s, SearchQuery q) throws Exception {
        Exception last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return c.fetch(s, q);
            } catch (Exception e) {
                last = e;
                if (e instanceof IllegalStateException) break;   // configuration (IA absente) : inutile de reessayer
                Thread.sleep(1000L * (1L << attempt));
            }
        }
        throw last;
    }

    private void markSync(UUID sourceId, String error) {
        tx.executeWithoutResult(s -> sources.findById(sourceId).ifPresent(src -> {
            src.setLastSync(Instant.now());
            src.setLastError(error);
        }));
    }
}
