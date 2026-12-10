package com.jobagent.campaign;

import com.jobagent.job.OpportunityFamily;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class CampaignDtos {
    private CampaignDtos() {}

    public record CampaignRequest(@NotBlank(message = "donnez un nom à la campagne") @Size(max = 120) String name,
                                  @NotNull(message = "choisissez un type d'opportunité") OpportunityFamily family,
                                  CampaignMode mode,
                                  @Valid CampaignCriteria criteria,
                                  @Valid CampaignSchedule schedule,
                                  @Min(0) @Max(100) Integer minScore,
                                  @Min(0) @Max(50) Integer dailyQuota,
                                  @Min(0) @Max(200) Integer weeklyQuota,
                                  @Size(max = 30) List<UUID> documentIds,
                                  LocalDate startsOn,
                                  LocalDate endsOn,
                                  Long version) {}

    public record CampaignDto(UUID id, String name, OpportunityFamily family, CampaignStatus status, CampaignMode mode,
                              CampaignCriteria criteria, int criteriaVersion, CampaignSchedule schedule, int minScore,
                              int dailyQuota, int weeklyQuota, List<UUID> documentIds, LocalDate startsOn,
                              LocalDate endsOn, Instant nextRunAt, Instant lastRunAt, Instant createdAt,
                              Instant updatedAt, long version, ExecutionDto lastExecution) {
        static CampaignDto of(Campaign c) {
            return of(c, null);
        }

        static CampaignDto of(Campaign c, CampaignExecution last) {
            return new CampaignDto(c.getId(), c.getName(), c.getFamily(), c.getStatus(), c.getMode(), c.getCriteria(),
                    c.getCriteriaVersion(), c.getSchedule(), c.getMinScore(), c.getDailyQuota(), c.getWeeklyQuota(),
                    c.getDocumentIds(), c.getStartsOn(), c.getEndsOn(), c.getNextRunAt(), c.getLastRunAt(),
                    c.getCreatedAt(), c.getUpdatedAt(), c.getVersion(), last == null ? null : ExecutionDto.of(last));
        }
    }

    public record ExecutionDto(UUID id, TriggerType trigger, ExecutionStatus status, int criteriaVersion,
                               Instant startedAt, Instant endedAt, int foundCount, int newCount, String errorCode,
                               String summary) {
        static ExecutionDto of(CampaignExecution e) {
            return new ExecutionDto(e.getId(), e.getTrigger(), e.getStatus(), e.getCriteriaVersion(), e.getStartedAt(),
                    e.getEndedAt(), e.getFoundCount(), e.getNewCount(), e.getErrorCode(), e.getSummary());
        }
    }
}
