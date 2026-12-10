package com.jobagent.job;

import com.jobagent.application.Application;
import com.jobagent.application.ApplicationRepository;
import com.jobagent.common.ApiException;
import com.jobagent.common.AuditService;
import com.jobagent.common.Hashing;
import com.jobagent.common.PageResponse;
import com.jobagent.common.Text;
import com.jobagent.matching.Decision;
import com.jobagent.matching.Match;
import com.jobagent.matching.MatchRepository;
import com.jobagent.matching.MatchService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class JobService {
    public record ImportResult(JobDtos.JobDetail job, boolean created) {}

    private final JobOfferRepository jobs;
    private final SourceRepository sources;
    private final MatchRepository matches;
    private final MatchService matchService;
    private final ApplicationRepository applications;
    private final AuditService audit;

    public JobService(JobOfferRepository jobs, SourceRepository sources, MatchRepository matches,
                      MatchService matchService, ApplicationRepository applications, AuditService audit) {
        this.jobs = jobs;
        this.sources = sources;
        this.matches = matches;
        this.matchService = matchService;
        this.applications = applications;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<JobDtos.JobListItem> search(UUID userId, String q, String country, OpportunityFamily family, Integer minScore,
                                                    VisaStatus visa, Decision decision, Boolean saved,
                                                    boolean includeExpired, String sort, Integer page, Integer size) {
        Sort order = "date".equals(sort) ? Sort.by(Sort.Direction.DESC, "createdAt")
                : Sort.by(Sort.Direction.DESC, "score").and(Sort.by(Sort.Direction.DESC, "createdAt"));
        String like = Text.isBlank(q) ? null : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        boolean includeArchived = decision == Decision.ARCHIVE || Boolean.TRUE.equals(saved);
        Page<Match> result = matches.search(userId, like, Text.isBlank(country) ? null : country, family, minScore, visa,
                decision, saved, includeExpired, includeArchived,
                PageRequest.of(page == null ? 0 : Math.max(0, page), PageResponse.clampSize(size), order));
        Map<UUID, JobOffer> byId = jobs.findAllById(result.getContent().stream().map(Match::getJobId).toList())
                .stream().collect(Collectors.toMap(JobOffer::getId, Function.identity()));
        Map<UUID, Application> apps = applicationsFor(userId, byId.keySet());
        return PageResponse.of(result, m -> listItem(byId.get(m.getJobId()), m, apps.get(m.getJobId())));
    }

    @Transactional(readOnly = true)
    public List<JobDtos.JobListItem> recent(UUID userId, int limit) {
        return search(userId, null, null, null, null, null, null, null, false, "date", 0, limit).content();
    }

    @Transactional(readOnly = true)
    public JobDtos.JobDetail detail(UUID userId, UUID jobId) {
        Match m = matches.findByUserIdAndJobId(userId, jobId).orElseThrow(() -> ApiException.notFound("Offre"));
        JobOffer j = jobs.findById(jobId).orElseThrow(() -> ApiException.notFound("Offre"));
        return detail(j, m, applications.findByUserIdAndJobId(userId, jobId).orElse(null));
    }

    /** Offre visible par l'utilisatrice (score existant), sinon 404 : aucune fuite d'existence. */
    @Transactional(readOnly = true)
    public JobOffer visibleJob(UUID userId, UUID jobId) {
        matches.findByUserIdAndJobId(userId, jobId).orElseThrow(() -> ApiException.notFound("Offre"));
        return jobs.findById(jobId).orElseThrow(() -> ApiException.notFound("Offre"));
    }

    @Transactional
    public ImportResult importManual(UUID userId, JobDtos.ImportRequest req) {
        String canonical;
        try {
            canonical = UrlNormalizer.canonical(req.url());
        } catch (IllegalArgumentException e) {
            throw new ApiException(com.jobagent.common.ErrorCode.VALIDATION, "URL de l'offre invalide");
        }
        // Dedoublonnage : meme URL canonique deja connue (offre publique ou import precedent de l'utilisatrice).
        Optional<JobOffer> existing = jobs.findVisibleByCanonicalUrl(canonical, userId).stream().findFirst();
        if (existing.isPresent()) {
            JobOffer j = existing.get();
            Match m = matches.findByUserIdAndJobId(userId, j.getId()).orElseGet(() -> matchService.compute(userId, j));
            return new ImportResult(detail(j, m, applications.findByUserIdAndJobId(userId, j.getId()).orElse(null)), false);
        }
        Source manual = sources.findById(Source.MANUAL_ID).orElseThrow();
        JobOffer j = new JobOffer(manual, userId, userId + ":" + Hashing.sha256(canonical).substring(0, 32), canonical);
        OfferNormalizer.fill(j, Text.clean(req.title()), Text.clean(req.company()), Text.clean(req.location()),
                req.country(), OfferNormalizer.plainText(req.description()), req.recipientEmail(), req.contractType(),
                req.remoteType(), null, null, Instant.now(), null);
        jobs.save(j);
        Match m = matchService.compute(userId, j);
        m.setArchived(false);
        audit.record(userId, "JOB_IMPORTED", "JOB", j.getId(), Map.of("score", m.getScore()));
        return new ImportResult(detail(j, m, null), true);
    }

    @Transactional
    public JobDtos.MatchDto rematch(UUID userId, UUID jobId) {
        JobOffer j = visibleJob(userId, jobId);
        return JobDtos.MatchDto.of(matchService.compute(userId, j));
    }

    @Transactional
    public void flag(UUID userId, UUID jobId, Boolean saved, Boolean archived) {
        Match m = matches.findByUserIdAndJobId(userId, jobId).orElseThrow(() -> ApiException.notFound("Offre"));
        if (saved != null) m.setSaved(saved);
        if (archived != null) m.setArchived(archived);
    }

    private Map<UUID, Application> applicationsFor(UUID userId, Collection<UUID> jobIds) {
        if (jobIds.isEmpty()) return Map.of();
        return applications.findByUserIdAndJobIdIn(userId, jobIds).stream()
                .collect(Collectors.toMap(Application::getJobId, Function.identity(), (a, b) -> a));
    }

    public static JobDtos.JobListItem listItem(JobOffer j, Match m, Application a) {
        return new JobDtos.JobListItem(j.getId(), j.getTitle(), j.getCompany(), j.getLocation(), j.getCountry(),
                j.getRemoteType(), j.getContractType(), j.getSource().getName(), j.getCanonicalUrl(), j.getPublishedAt(),
                j.isExpired(), j.getVisaStatus(), m == null ? null : m.getScore(), m == null ? null : m.getDecision(),
                m != null && m.isSaved(), m != null && m.isArchived(), a == null ? null : a.getId(),
                a == null ? null : a.getStatus(), j.getFamily(), j.getAvailability(), j.getDeadlineAt(), j.getCollectedAt(),
                j.getLastVerifiedAt());
    }

    public static JobDtos.JobDetail detail(JobOffer j, Match m, Application a) {
        return new JobDtos.JobDetail(j.getId(), j.getTitle(), j.getCompany(), j.getLocation(), j.getCountry(),
                j.getRemoteType(), j.getContractType(), j.getSource().getName(), j.getCanonicalUrl(), j.getPublishedAt(),
                j.isExpired(), j.getVisaStatus(), m == null ? null : m.getScore(), m == null ? null : m.getDecision(),
                m != null && m.isSaved(), m != null && m.isArchived(), a == null ? null : a.getId(),
                a == null ? null : a.getStatus(), j.getDescription(), j.getRecipientEmail(),
                JobDtos.describe(j.getLanguageRequirements()), JobDtos.MatchDto.of(m), j.getFamily(), j.getAvailability(),
                j.getDeadlineAt(), j.getCollectedAt(), j.getLastVerifiedAt());
    }
}
