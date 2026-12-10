package com.jobagent.campaign;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Executor;

/**
 * Agent orchestrateur : lit les campagnes actives dont l'heure est venue, reserve chacune une seule fois
 * (verrou optimiste : n8n et le planificateur interne peuvent appeler en meme temps sans doublon), planifie
 * la suivante et lance les recherches en arriere-plan. Aucun pays ni metier n'est code ici : tout vient
 * des campagnes enregistrees.
 */
@Service
public class CampaignOrchestrator {
    public record TickResult(int due, int started, int recovered, List<UUID> executionIds) {}

    static final int MAX_PER_TICK = 20;
    /** Une execution « en cours » depuis plus longtemps est consideree interrompue (redemarrage...). */
    static final Duration STALE_AFTER = Duration.ofMinutes(30);
    private static final Logger log = LoggerFactory.getLogger(CampaignOrchestrator.class);

    private final CampaignRepository campaigns;
    private final CampaignExecutionRepository executions;
    private final CampaignRunner runner;
    private final TransactionTemplate tx;
    private final Executor executor;
    private final Clock clock;
    private final boolean schedulerEnabled;

    public CampaignOrchestrator(CampaignRepository campaigns, CampaignExecutionRepository executions, CampaignRunner runner,
                                TransactionTemplate tx, @Qualifier("taskExecutor") Executor executor, Optional<Clock> clock,
                                @Value("${jobagent.orchestrator.enabled:true}") boolean schedulerEnabled) {
        this.campaigns = campaigns;
        this.executions = executions;
        this.runner = runner;
        this.tx = tx;
        this.executor = executor;
        this.clock = clock.orElse(Clock.systemUTC());
        this.schedulerEnabled = schedulerEnabled;
    }

    /** Planificateur interne (toutes les 5 min) : fonctionne meme si le workflow n8n n'est pas importe. */
    @Scheduled(initialDelayString = "${jobagent.orchestrator.initial-delay-ms:60000}",
            fixedDelayString = "${jobagent.orchestrator.interval-ms:300000}")
    void scheduledTick() {
        if (!schedulerEnabled) return;
        TickResult r = tick();
        if (r.started() > 0 || r.recovered() > 0) log.info("Orchestrateur : {} recherche(s) lancee(s), {} reprise(s)", r.started(), r.recovered());
    }

    public TickResult tick() {
        Instant now = clock.instant();
        int recovered = recoverStale(now);
        List<Campaign> due = tx.execute(s -> campaigns.findByStatusInAndNextRunAtLessThanEqualOrderByNextRunAtAsc(
                List.of(CampaignStatus.ACTIVE), now));
        List<UUID> started = new ArrayList<>();
        for (Campaign c : due.stream().limit(MAX_PER_TICK).toList()) {
            try {
                UUID id = tx.execute(s -> claim(c.getId(), now));
                if (id != null) started.add(id);
            } catch (ObjectOptimisticLockingFailureException e) {
                log.debug("Campagne {} deja reservee par un autre appel", c.getId());
            }
        }
        started.forEach(id -> executor.execute(() -> runner.execute(id)));
        return new TickResult(due.size(), started.size(), recovered, started);
    }

    /** Reserve la campagne : planifie la prochaine execution et cree celle-ci. Null si plus rien a faire. */
    private UUID claim(UUID campaignId, Instant now) {
        Campaign c = campaigns.findById(campaignId).orElse(null);
        if (c == null || c.getStatus() != CampaignStatus.ACTIVE || c.getNextRunAt() == null || c.getNextRunAt().isAfter(now)) return null;
        CampaignSchedule s = c.getSchedule();
        if (c.getEndsOn() != null && c.getEndsOn().isBefore(now.atZone(s.zone()).toLocalDate())) {
            c.setStatus(CampaignStatus.ENDED);
            c.setNextRunAt(null);
            return null;
        }
        c.setNextRunAt(s.nextRun(now, c.getStartsOn(), c.getEndsOn()).orElse(null));
        if (c.getNextRunAt() == null && s.frequency() != CampaignSchedule.Frequency.MANUAL) c.setStatus(CampaignStatus.ENDED);
        campaigns.saveAndFlush(c);
        if (executions.existsByCampaignIdAndStatusIn(c.getId(), CampaignRunner.IN_PROGRESS)) return null;
        return executions.save(new CampaignExecution(c, TriggerType.SCHEDULED)).getId();
    }

    private int recoverStale(Instant now) {
        return Objects.requireNonNullElse(tx.execute(s -> {
            List<CampaignExecution> stale = executions.findByStatusInAndStartedAtBefore(CampaignRunner.IN_PROGRESS, now.minus(STALE_AFTER));
            stale.forEach(e -> {
                e.setStatus(ExecutionStatus.FAILED);
                e.setErrorCode("INTERRUPTED");
                e.setSummary("Recherche interrompue (redémarrage du serveur ?). Elle sera relancée au prochain créneau.");
                e.setEndedAt(now);
            });
            return stale.size();
        }), 0);
    }
}
