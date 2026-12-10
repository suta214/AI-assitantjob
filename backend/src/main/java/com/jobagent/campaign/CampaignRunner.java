package com.jobagent.campaign;

import com.jobagent.application.ApplicationAutopilot;
import com.jobagent.common.ApiException;
import com.jobagent.common.AuditService;
import com.jobagent.common.ErrorCode;
import com.jobagent.common.Text;
import com.jobagent.geo.GeoData;
import com.jobagent.job.CollectionService;
import com.jobagent.job.CollectionService.CollectResult;
import com.jobagent.job.JobOffer;
import com.jobagent.job.JobOfferRepository;
import com.jobagent.job.OpportunityFamily;
import com.jobagent.job.connector.SearchQuery;
import com.jobagent.matching.Match;
import com.jobagent.matching.MatchService;
import com.jobagent.profile.PreferenceData;
import com.jobagent.profile.PreferenceService;
import com.jobagent.profile.ProfileData;
import com.jobagent.profile.ProfileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Execute une recherche pour une campagne : collecte sur les sources actives de sa famille, filtre selon
 * ses criteres, rattache les opportunites retenues, calcule la compatibilite avec le profil et notifie
 * les nouveautes compatibles. Aucune candidature n'est envoyee ici.
 */
@Service
public class CampaignRunner {
    static final Set<ExecutionStatus> IN_PROGRESS = EnumSet.of(ExecutionStatus.PENDING, ExecutionStatus.RUNNING);
    /** Les resultats d'une meme recherche sont reutilises 30 min : moins d'appels aux sources. */
    static final Duration CACHE_TTL = Duration.ofMinutes(30);
    private static final Logger log = LoggerFactory.getLogger(CampaignRunner.class);

    private record Cached(Instant at, CollectResult result) {}

    private final CampaignRepository campaigns;
    private final CampaignExecutionRepository executions;
    private final CollectionService collection;
    private final JobOfferRepository jobs;
    private final MatchService matching;
    private final ProfileService profiles;
    private final PreferenceService preferences;
    private final GeoData geo;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final AuditService audit;
    private final Clock clock;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    private final ApplicationAutopilot autopilot;

    public CampaignRunner(CampaignRepository campaigns, CampaignExecutionRepository executions, CollectionService collection,
                          JobOfferRepository jobs, MatchService matching, ProfileService profiles,
                          PreferenceService preferences, GeoData geo, JdbcTemplate jdbc, TransactionTemplate tx,
                          AuditService audit, ApplicationAutopilot autopilot, Optional<Clock> clock) {
        this.campaigns = campaigns;
        this.executions = executions;
        this.collection = collection;
        this.jobs = jobs;
        this.matching = matching;
        this.profiles = profiles;
        this.preferences = preferences;
        this.geo = geo;
        this.jdbc = jdbc;
        this.tx = tx;
        this.audit = audit;
        this.autopilot = autopilot;
        this.clock = clock.orElse(Clock.systemUTC());
    }

    /** Recherche manuelle demandee par l'utilisateur : cree l'execution (en attente). */
    public CampaignExecution startManual(UUID userId, UUID campaignId) {
        return tx.execute(s -> {
            Campaign c = campaigns.findByIdAndUserId(campaignId, userId).orElseThrow(() -> ApiException.notFound("Campagne"));
            if (c.getStatus() == CampaignStatus.ARCHIVED) {
                throw new ApiException(ErrorCode.INVALID_STATE, "Une campagne archivée ne peut pas être lancée.");
            }
            if (executions.existsByCampaignIdAndStatusIn(c.getId(), IN_PROGRESS)) {
                throw new ApiException(ErrorCode.RUN_IN_PROGRESS, "Une recherche est déjà en cours pour cette campagne.");
            }
            CampaignExecution e = executions.save(new CampaignExecution(c, TriggerType.MANUAL));
            audit.record(userId, "CAMPAIGN_RUN_REQUESTED", "CAMPAIGN", c.getId(), null);
            return e;
        });
    }

    /** Execute une execution en attente. Ne leve jamais d'exception : le resultat est consigne dans l'execution. */
    public void execute(UUID executionId) {
        CampaignExecution e = tx.execute(s -> executions.findById(executionId).orElse(null));
        if (e == null || e.getStatus() != ExecutionStatus.PENDING) return;
        Campaign c = tx.execute(s -> campaigns.findById(e.getCampaignId()).orElse(null));
        if (c == null) return;
        update(executionId, x -> x.setStatus(ExecutionStatus.RUNNING));
        try {
            Outcome o = run(c, executionId);
            if (!o.failed && !o.compatibleJobs.isEmpty() && !cancelled(executionId)) afterSearch(c, o);
            update(executionId, x -> {
                if (x.getStatus() == ExecutionStatus.CANCELLED) return;
                x.setStatus(o.failed ? ExecutionStatus.FAILED : ExecutionStatus.SUCCEEDED);
                x.setFoundCount(o.accepted);
                x.setNewCount(o.newLinks);
                x.setErrorCode(o.failed ? "SOURCES_UNAVAILABLE" : null);
                x.setSummary(Text.truncate(o.summary, 1000));
                x.setEndedAt(clock.instant());
            });
            if (o.newCompatible > 0) notifyUser(c, o.newCompatible);
        } catch (Exception ex) {
            log.warn("Execution {} de la campagne {} en echec : {}", executionId, c.getId(), ex.toString());
            update(executionId, x -> {
                x.setStatus(ExecutionStatus.FAILED);
                x.setErrorCode(Text.truncate(ex.getClass().getSimpleName(), 80));
                x.setSummary(Text.truncate("Erreur pendant la recherche : " + ex.getMessage(), 1000));
                x.setEndedAt(clock.instant());
            });
        } finally {
            tx.executeWithoutResult(s -> campaigns.findById(c.getId()).ifPresent(fresh -> fresh.setLastRunAt(clock.instant())));
        }
    }

    private static final class Outcome {
        int collected, accepted, newLinks, newCompatible;
        /** Nouvelles offres compatibles et leur score, pour la preparation des dossiers. */
        final Map<UUID, Integer> compatibleJobs = new LinkedHashMap<>();
        boolean failed;
        String summary;
    }

    private Outcome run(Campaign c, UUID executionId) {
        Outcome o = new Outcome();
        CampaignCriteria criteria = c.getCriteria();
        CollectResult result = collectCached(c.getFamily(), buildQuery(criteria));
        o.collected = result.jobIds().size();
        if (result.fetched() == 0 && result.jobIds().isEmpty() && result.errors().isEmpty()) {
            o.summary = "Aucune source active pour ce type d'opportunité pour l'instant. "
                    + "Activez une source dans Paramètres ou importez une offre par son lien.";
            return o;
        }
        if (result.fetched() == 0 && !result.errors().isEmpty()) {
            o.failed = true;
            o.summary = "Sources indisponibles : " + String.join(" ; ", result.errors());
            return o;
        }
        ProfileData profile = profiles.get(c.getUserId());
        PreferenceData prefs = preferences.get(c.getUserId());
        Function<String, String> continentOf = code -> geo.country(code).map(GeoData.Country::continent).orElse(null);
        Map<String, Integer> rejected = new TreeMap<>();
        Instant now = clock.instant();
        int i = 0;
        for (UUID jobId : new LinkedHashSet<>(result.jobIds())) {
            if (++i % 25 == 0 && cancelled(executionId)) {
                o.summary = "Recherche arrêtée à votre demande.";
                return o;
            }
            JobOffer job = jobs.findById(jobId).orElse(null);
            if (job == null || (job.getOwnerUserId() != null && !job.getOwnerUserId().equals(c.getUserId()))) continue;
            Optional<String> reason = CampaignFilter.reject(criteria, job, profile.country(), continentOf, now);
            if (reason.isPresent()) {
                rejected.merge(reason.get().replaceAll(" :.*", ""), 1, Integer::sum);
                continue;
            }
            o.accepted++;
            boolean linked = Boolean.TRUE.equals(tx.execute(s -> link(c.getId(), jobId, now)));
            Match m = matching.compute(c.getUserId(), job, profile, prefs, c.getMinScore());
            if (linked) {
                o.newLinks++;
                if (m.getScore() >= c.getMinScore()) {
                    o.newCompatible++;
                    o.compatibleJobs.put(jobId, m.getScore());
                }
            }
        }
        StringBuilder sb = new StringBuilder()
                .append(o.collected).append(" offre(s) examinée(s), ")
                .append(o.accepted).append(" correspondant à la campagne, ")
                .append(o.newLinks).append(" nouvelle(s), dont ")
                .append(o.newCompatible).append(" compatible(s) (score ≥ ").append(c.getMinScore()).append(").");
        if (!rejected.isEmpty()) {
            sb.append(" Écartées : ");
            rejected.forEach((k, v) -> sb.append(k).append(" (").append(v).append("), "));
            sb.setLength(sb.length() - 2);
            sb.append('.');
        }
        if (!result.errors().isEmpty()) sb.append(" Sources en erreur : ").append(String.join(" ; ", result.errors()));
        o.summary = sb.toString();
        return o;
    }

    /** Termes envoyes aux sources qui acceptent une recherche : postes, sinon competences, sinon domaines. */
    static SearchQuery buildQuery(CampaignCriteria c) {
        List<String> terms = !c.titles().isEmpty() ? c.titles() : !c.skills().isEmpty() ? c.skills() : c.domains();
        return new SearchQuery(terms.stream().limit(3).toList(), 150);
    }

    private CollectResult collectCached(OpportunityFamily family, SearchQuery q) {
        String key = family + "|" + String.join("|", q.keywords()).toLowerCase(Locale.ROOT);
        Instant now = clock.instant();
        Cached hit = cache.get(key);
        if (hit != null && hit.at().plus(CACHE_TTL).isAfter(now)) return hit.result();
        CollectResult r = collection.collect(q, family);
        if (r.errors().isEmpty()) cache.put(key, new Cached(now, r));
        cache.entrySet().removeIf(en -> en.getValue().at().plus(CACHE_TTL).isBefore(now));
        return r;
    }

    private boolean link(UUID campaignId, UUID jobId, Instant now) {
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM app.campaign_opportunities WHERE campaign_id = ? AND job_id = ?",
                Integer.class, campaignId, jobId);
        if (exists != null && exists > 0) return false;
        jdbc.update("INSERT INTO app.campaign_opportunities (campaign_id, job_id, first_seen_at) VALUES (?, ?, ?)",
                campaignId, jobId, java.sql.Timestamp.from(now));
        return true;
    }

    private boolean cancelled(UUID executionId) {
        return tx.execute(s -> executions.findById(executionId).map(x -> x.getStatus() == ExecutionStatus.CANCELLED).orElse(true));
    }

    private void update(UUID executionId, java.util.function.Consumer<CampaignExecution> change) {
        tx.executeWithoutResult(s -> executions.findById(executionId).ifPresent(change));
    }

    /** Preparation (mode assiste) ou envoi (mode automatique) des dossiers, puis compte rendu dans l'historique. */
    private void afterSearch(Campaign c, Outcome o) {
        List<UUID> best = o.compatibleJobs.entrySet().stream()
                .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed()).map(Map.Entry::getKey).toList();
        ApplicationAutopilot.Result r;
        try {
            r = autopilot.handle(c, best);
        } catch (RuntimeException ex) {
            log.warn("Preparation des dossiers de la campagne {} en echec : {}", c.getId(), ex.toString());
            return;
        }
        if (r.prepared() == 0) return;
        String line = " Dossiers : " + r.prepared() + " préparé(s)"
                + (r.sent() > 0 ? ", " + r.sent() + " envoyé(s) automatiquement" : "")
                + (r.toValidate() > 0 ? ", " + r.toValidate() + " à valider" : "") + ".";
        o.summary = Objects.toString(o.summary, "") + line;
        String title = r.sent() > 0 ? r.sent() + " candidature(s) envoyée(s)" : r.toValidate() + " dossier(s) à valider";
        jdbc.update("INSERT INTO app.notifications (id, user_id, type, title, body, link, is_read, created_at) VALUES (?,?,?,?,?,?,FALSE,?)",
                UUID.randomUUID(), c.getUserId(), r.sent() > 0 ? "INFO" : "TO_VALIDATE", Text.truncate(title, 200),
                "Campagne « " + c.getName() + " » :" + line, "/applications", java.sql.Timestamp.from(clock.instant()));
    }

    private void notifyUser(Campaign c, int count) {
        jdbc.update("INSERT INTO app.notifications (id, user_id, type, title, body, link, is_read, created_at) VALUES (?,?,?,?,?,?,FALSE,?)",
                UUID.randomUUID(), c.getUserId(), "INFO",
                Text.truncate(count + " nouvelle(s) opportunité(s) compatible(s)", 200),
                "Campagne « " + c.getName() + " » : " + count + " nouvelle(s) opportunité(s) avec un score d'au moins "
                        + c.getMinScore() + ".",
                "/jobs", java.sql.Timestamp.from(clock.instant()));
    }
}
