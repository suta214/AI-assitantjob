package com.jobagent.campaign;

import com.jobagent.campaign.CampaignDtos.CampaignDto;
import com.jobagent.campaign.CampaignDtos.CampaignRequest;
import com.jobagent.campaign.CampaignDtos.ExecutionDto;
import com.jobagent.common.ApiException;
import com.jobagent.common.AuditService;
import com.jobagent.common.ErrorCode;
import com.jobagent.common.PageResponse;
import com.jobagent.document.DocumentRepository;
import com.jobagent.geo.GeoData;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

/** Gestion des campagnes de recherche : chaque operation est limitee aux campagnes de l'utilisateur connecte. */
@Service
public class CampaignService {
    static final int MAX_CAMPAIGNS = 50;
    static final int DEFAULT_MIN_SCORE = 60;
    static final int DEFAULT_DAILY_QUOTA = 5;
    static final int DEFAULT_WEEKLY_QUOTA = 20;
    /** En mode automatique, un score plancher evite d'envoyer des candidatures peu pertinentes. */
    static final int AUTOMATIC_MIN_SCORE = 50;

    private final CampaignRepository repo;
    private final CampaignExecutionRepository executions;
    private final DocumentRepository documents;
    private final GeoData geo;
    private final AuditService audit;
    private final Clock clock;

    public CampaignService(CampaignRepository repo, CampaignExecutionRepository executions, DocumentRepository documents,
                           GeoData geo, AuditService audit, Optional<Clock> clock) {
        this.repo = repo;
        this.executions = executions;
        this.documents = documents;
        this.geo = geo;
        this.audit = audit;
        this.clock = clock.orElse(Clock.systemUTC());
    }

    @Transactional
    public List<CampaignDto> list(UUID userId, boolean includeArchived) {
        List<Campaign> all = includeArchived ? repo.findByUserIdOrderByCreatedAtDesc(userId)
                : repo.findByUserIdAndStatusNotOrderByCreatedAtDesc(userId, CampaignStatus.ARCHIVED);
        all.forEach(this::refreshEnded);
        return all.stream().map(this::withLast).toList();
    }

    @Transactional
    public CampaignDto get(UUID userId, UUID id) {
        Campaign c = owned(userId, id);
        refreshEnded(c);
        return withLast(c);
    }

    @Transactional
    public CampaignDto create(UUID userId, CampaignRequest req) {
        if (repo.countByUserId(userId) >= MAX_CAMPAIGNS) {
            throw new ApiException(ErrorCode.BUSINESS_RULE, "Vous avez atteint la limite de " + MAX_CAMPAIGNS
                    + " campagnes. Archivez ou supprimez une campagne existante.");
        }
        if (req.endsOn() != null && req.endsOn().isBefore(today(req.schedule()))) {
            throw new ApiException(ErrorCode.VALIDATION, "La date de fin est déjà passée.");
        }
        Campaign c = new Campaign(userId);
        apply(userId, c, req);
        repo.save(c);
        audit.record(userId, "CAMPAIGN_CREATED", "CAMPAIGN", c.getId(), Map.of("family", c.getFamily().name()));
        return CampaignDto.of(c);
    }

    @Transactional
    public CampaignDto update(UUID userId, UUID id, CampaignRequest req) {
        Campaign c = owned(userId, id);
        if (req.version() != null && req.version() != c.getVersion()) {
            throw new ApiException(ErrorCode.STALE_VERSION, "Cette campagne a été modifiée entre-temps. Rechargez la page.");
        }
        if (c.getStatus() == CampaignStatus.ARCHIVED) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Une campagne archivée ne peut plus être modifiée. Dupliquez-la.");
        }
        apply(userId, c, req);
        if (c.getStatus() == CampaignStatus.ACTIVE) schedule(c);
        c.touch();
        audit.record(userId, "CAMPAIGN_UPDATED", "CAMPAIGN", c.getId(), Map.of("criteriaVersion", c.getCriteriaVersion()));
        return CampaignDto.of(c);
    }

    @Transactional
    public CampaignDto duplicate(UUID userId, UUID id) {
        Campaign src = owned(userId, id);
        if (repo.countByUserId(userId) >= MAX_CAMPAIGNS) {
            throw new ApiException(ErrorCode.BUSINESS_RULE, "Limite de " + MAX_CAMPAIGNS + " campagnes atteinte.");
        }
        Campaign c = new Campaign(userId);
        c.setName(truncate(src.getName() + " (copie)", 120));
        c.setFamily(src.getFamily());
        c.setMode(src.getMode());
        c.setCriteria(src.getCriteria());
        c.setSchedule(src.getSchedule());
        c.setMinScore(src.getMinScore());
        c.setDailyQuota(src.getDailyQuota());
        c.setWeeklyQuota(src.getWeeklyQuota());
        c.setDocumentIds(src.getDocumentIds());
        c.setStartsOn(src.getStartsOn());
        c.setEndsOn(src.getEndsOn());
        repo.save(c);
        audit.record(userId, "CAMPAIGN_DUPLICATED", "CAMPAIGN", c.getId(), Map.of("source", src.getId().toString()));
        return CampaignDto.of(c);
    }

    @Transactional
    public CampaignDto activate(UUID userId, UUID id) {
        Campaign c = owned(userId, id);
        if (c.getStatus() == CampaignStatus.ARCHIVED) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Une campagne archivée ne peut pas être réactivée. Dupliquez-la.");
        }
        if (c.getEndsOn() != null && c.getEndsOn().isBefore(today(c.getSchedule()))) {
            throw new ApiException(ErrorCode.BUSINESS_RULE, "La date de fin est dépassée : modifiez-la avant d'activer la campagne.");
        }
        c.setStatus(CampaignStatus.ACTIVE);
        schedule(c);
        c.touch();
        audit.record(userId, "CAMPAIGN_ACTIVATED", "CAMPAIGN", c.getId(), null);
        return CampaignDto.of(c);
    }

    @Transactional
    public CampaignDto pause(UUID userId, UUID id) {
        Campaign c = owned(userId, id);
        if (c.getStatus() != CampaignStatus.ACTIVE) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Seule une campagne active peut être mise en pause.");
        }
        c.setStatus(CampaignStatus.PAUSED);
        c.setNextRunAt(null);
        c.touch();
        audit.record(userId, "CAMPAIGN_PAUSED", "CAMPAIGN", c.getId(), null);
        return CampaignDto.of(c);
    }

    @Transactional
    public CampaignDto resume(UUID userId, UUID id) {
        Campaign c = owned(userId, id);
        if (c.getStatus() != CampaignStatus.PAUSED) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Seule une campagne en pause peut être reprise.");
        }
        return activate(userId, id);
    }

    @Transactional
    public CampaignDto archive(UUID userId, UUID id) {
        Campaign c = owned(userId, id);
        c.setStatus(CampaignStatus.ARCHIVED);
        c.setNextRunAt(null);
        c.touch();
        audit.record(userId, "CAMPAIGN_ARCHIVED", "CAMPAIGN", c.getId(), null);
        return CampaignDto.of(c);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        Campaign c = owned(userId, id);
        repo.delete(c);
        audit.record(userId, "CAMPAIGN_DELETED", "CAMPAIGN", id, null);
    }

    /** Arret d urgence : toutes les campagnes actives passent en pause et les recherches en cours sont annulees. */
    @Transactional
    public int emergencyStop(UUID userId) {
        int paused = 0;
        for (Campaign c : repo.findByUserIdOrderByCreatedAtDesc(userId)) {
            if (c.getStatus() == CampaignStatus.ACTIVE) {
                c.setStatus(CampaignStatus.PAUSED);
                c.setNextRunAt(null);
                c.touch();
                paused++;
            }
        }
        var running = executions.findByUserIdAndStatusIn(userId, CampaignRunner.IN_PROGRESS);
        running.forEach(e -> {
            e.setStatus(ExecutionStatus.CANCELLED);
            e.setSummary("Arrêtée par l'arrêt d'urgence.");
            e.setEndedAt(java.time.Instant.now(clock));
        });
        audit.record(userId, "EMERGENCY_STOP", "CAMPAIGN", null, Map.of("paused", paused, "cancelled", running.size()));
        return paused;
    }

    @Transactional(readOnly = true)
    public PageResponse<ExecutionDto> executions(UUID userId, UUID id, int page, Integer size) {
        owned(userId, id);
        var result = executions.findByCampaignIdAndUserIdOrderByStartedAtDesc(id, userId,
                PageRequest.of(Math.max(page, 0), PageResponse.clampSize(size)));
        return PageResponse.of(result, ExecutionDto::of);
    }

    // --- interne ---------------------------------------------------------------------

    private CampaignDto withLast(Campaign c) {
        return CampaignDto.of(c, executions.findFirstByCampaignIdOrderByStartedAtDesc(c.getId()).orElse(null));
    }

    private Campaign owned(UUID userId, UUID id) {
        return repo.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Campagne"));
    }

    private void apply(UUID userId, Campaign c, CampaignRequest req) {
        CampaignCriteria criteria = (req.criteria() == null ? CampaignCriteria.empty() : req.criteria()).normalized();
        CampaignSchedule sched = (req.schedule() == null ? CampaignSchedule.defaults("UTC") : req.schedule());
        CampaignMode mode = req.mode() == null ? CampaignMode.ASSISTED : req.mode();
        int minScore = req.minScore() == null ? DEFAULT_MIN_SCORE : req.minScore();
        int daily = req.dailyQuota() == null ? DEFAULT_DAILY_QUOTA : req.dailyQuota();
        int weekly = req.weeklyQuota() == null ? Math.max(DEFAULT_WEEKLY_QUOTA, daily) : req.weeklyQuota();
        List<UUID> docs = req.documentIds() == null ? List.of() : req.documentIds().stream().distinct().toList();

        List<String> problems = new ArrayList<>();
        for (String cat : criteria.categories()) {
            if (!CampaignCategories.allowed(req.family(), cat)) problems.add("catégorie « " + cat + " » inconnue pour ce type d'opportunité");
        }
        for (String code : criteria.allCountryCodes()) {
            if (geo.country(code).isEmpty()) problems.add("pays inconnu : " + code);
        }
        for (String cont : criteria.geo().continents()) {
            if (!CampaignCriteria.CONTINENTS.contains(cont)) problems.add("continent inconnu : " + cont);
        }
        String schedProblem = sched.problem();
        if (schedProblem != null) problems.add(schedProblem);
        if (req.startsOn() != null && req.endsOn() != null && req.endsOn().isBefore(req.startsOn())) {
            problems.add("la date de fin doit suivre la date de début");
        }
        if (weekly < daily) problems.add("le quota hebdomadaire doit être au moins égal au quota quotidien");
        if (mode == CampaignMode.AUTOMATIC && minScore < AUTOMATIC_MIN_SCORE) {
            problems.add("en mode automatique, le score minimum doit être d'au moins " + AUTOMATIC_MIN_SCORE);
        }
        var job = criteria.job();
        if (job != null && job.salaryMin() != null && job.salaryMax() != null && job.salaryMax() < job.salaryMin()) {
            problems.add("le salaire maximum doit être supérieur au minimum");
        }
        if (job != null && job.experienceMin() != null && job.experienceMax() != null && job.experienceMax() < job.experienceMin()) {
            problems.add("l'expérience maximale doit être supérieure à la minimale");
        }
        if (!docs.isEmpty() && documents.findByIdInAndUserId(docs, userId).size() != docs.size()) {
            problems.add("un document sélectionné n'existe pas ou ne vous appartient pas");
        }
        if (!problems.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION, "Campagne invalide : " + String.join(" ; ", problems) + ".");
        }

        c.setName(req.name().trim());
        c.setFamily(req.family());
        c.setMode(mode);
        c.setCriteria(criteria);
        c.setSchedule(sched);
        c.setMinScore(minScore);
        c.setDailyQuota(daily);
        c.setWeeklyQuota(weekly);
        c.setDocumentIds(docs);
        c.setStartsOn(req.startsOn());
        c.setEndsOn(req.endsOn());
    }

    private void schedule(Campaign c) {
        c.setNextRunAt(c.getSchedule().nextRun(clock.instant(), c.getStartsOn(), c.getEndsOn()).orElse(null));
    }

    /** Une campagne active dont la date de fin est passee devient ENDED (exigence T17). */
    private void refreshEnded(Campaign c) {
        if (c.getStatus() == CampaignStatus.ACTIVE && c.getEndsOn() != null && c.getEndsOn().isBefore(today(c.getSchedule()))) {
            c.setStatus(CampaignStatus.ENDED);
            c.setNextRunAt(null);
            c.touch();
        }
    }

    private LocalDate today(CampaignSchedule s) {
        return Instant.now(clock).atZone(s == null ? java.time.ZoneOffset.UTC : s.zone()).toLocalDate();
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
