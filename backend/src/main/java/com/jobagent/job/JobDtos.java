package com.jobagent.job;

import com.jobagent.application.ApplicationStatus;
import com.jobagent.matching.Criterion;
import com.jobagent.matching.Decision;
import com.jobagent.matching.Eligibility;
import com.jobagent.matching.Languages;
import com.jobagent.matching.Match;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class JobDtos {
    private JobDtos() {}

    public record JobListItem(UUID id, String title, String company, String location, String country,
                              RemoteType remoteType, ContractType contractType, String sourceName, String canonicalUrl,
                              Instant publishedAt, boolean expired, VisaStatus visaStatus, Integer score,
                              Decision decision, boolean saved, boolean archived, UUID applicationId,
                              ApplicationStatus applicationStatus, OpportunityFamily family, Availability availability,
                              Instant deadlineAt, Instant collectedAt, Instant lastVerifiedAt) {}

    public record MatchDto(int score, Decision decision, Eligibility eligibility, List<Criterion> criteria,
                           List<String> blockers, List<String> unknowns, String modelVersion, Instant computedAt) {
        public static MatchDto of(Match m) {
            if (m == null) return null;
            var e = m.explanation();
            return new MatchDto(m.getScore(), m.getDecision(), m.getEligibility(), e.criteria(), e.blockers(),
                    e.unknowns(), m.getModelVersion(), m.getComputedAt());
        }
    }

    public record JobDetail(UUID id, String title, String company, String location, String country,
                            RemoteType remoteType, ContractType contractType, String sourceName, String canonicalUrl,
                            Instant publishedAt, boolean expired, VisaStatus visaStatus, Integer score,
                            Decision decision, boolean saved, boolean archived, UUID applicationId,
                            ApplicationStatus applicationStatus, String description, String recipientEmail,
                            List<String> languageRequirements, MatchDto match, OpportunityFamily family,
                            Availability availability, Instant deadlineAt, Instant collectedAt, Instant lastVerifiedAt) {}

    public record ImportRequest(
            @NotBlank @Size(max = 1000) String url,
            @NotBlank @Size(max = 300) String title,
            @Size(max = 300) String company,
            @Size(max = 300) String location,
            @Pattern(regexp = "^[A-Z]{2}$") String country,
            @NotBlank @Size(max = 60000) String description,
            @Email @Size(max = 320) String recipientEmail,
            ContractType contractType,
            RemoteType remoteType) {}

    public record FlagRequest(Boolean saved, Boolean archived) {}

    public static List<String> describe(List<Languages.Requirement> reqs) {
        return reqs.stream().map(r -> Languages.name(r.code()) + (r.level() == null ? "" : " " + r.level())
                + (r.implied() ? " (deduit de la langue de l'offre)" : r.required() ? " (exige)" : " (souhaite)")).toList();
    }
}
