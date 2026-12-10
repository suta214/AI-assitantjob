package com.jobagent.campaign;

import com.fasterxml.jackson.core.type.TypeReference;
import com.jobagent.common.Json;
import com.jobagent.job.OpportunityFamily;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "campaigns")
public class Campaign {
    @Id
    private UUID id = UUID.randomUUID();
    private UUID userId;
    private String name;
    @Enumerated(EnumType.STRING)
    private OpportunityFamily family;
    @Enumerated(EnumType.STRING)
    private CampaignStatus status = CampaignStatus.DRAFT;
    @Enumerated(EnumType.STRING)
    private CampaignMode mode = CampaignMode.ASSISTED;
    @Column(columnDefinition = "TEXT", nullable = false)
    private String criteria;
    private int criteriaVersion = 1;
    @Column(columnDefinition = "TEXT", nullable = false)
    private String schedule;
    private int minScore;
    private int dailyQuota;
    private int weeklyQuota;
    @Column(columnDefinition = "TEXT", nullable = false)
    private String documentIds = "[]";
    private LocalDate startsOn;
    private LocalDate endsOn;
    private Instant nextRunAt;
    private Instant lastRunAt;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();
    @Version
    private long version;

    protected Campaign() {}

    public Campaign(UUID userId) {
        this.userId = userId;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public OpportunityFamily getFamily() { return family; }
    public void setFamily(OpportunityFamily family) { this.family = family; }
    public CampaignStatus getStatus() { return status; }
    public void setStatus(CampaignStatus status) { this.status = status; }
    public CampaignMode getMode() { return mode; }
    public void setMode(CampaignMode mode) { this.mode = mode; }

    public CampaignCriteria getCriteria() {
        return Json.read(criteria, CampaignCriteria.class, CampaignCriteria.empty()).normalized();
    }

    /** Enregistre les criteres ; la version n'augmente que s'ils changent reellement. */
    public void setCriteria(CampaignCriteria c) {
        String json = Json.write(c.normalized());
        if (criteria != null && !criteria.equals(json)) criteriaVersion++;
        this.criteria = json;
    }

    public int getCriteriaVersion() { return criteriaVersion; }

    public CampaignSchedule getSchedule() {
        return Json.read(schedule, CampaignSchedule.class, CampaignSchedule.defaults("UTC")).normalized();
    }

    public void setSchedule(CampaignSchedule s) { this.schedule = Json.write(s.normalized()); }

    public int getMinScore() { return minScore; }
    public void setMinScore(int minScore) { this.minScore = minScore; }
    public int getDailyQuota() { return dailyQuota; }
    public void setDailyQuota(int dailyQuota) { this.dailyQuota = dailyQuota; }
    public int getWeeklyQuota() { return weeklyQuota; }
    public void setWeeklyQuota(int weeklyQuota) { this.weeklyQuota = weeklyQuota; }

    public List<UUID> getDocumentIds() {
        return Json.read(documentIds, new TypeReference<List<UUID>>() {}, List.of());
    }

    public void setDocumentIds(List<UUID> ids) { this.documentIds = Json.write(ids == null ? List.of() : ids); }

    public LocalDate getStartsOn() { return startsOn; }
    public void setStartsOn(LocalDate startsOn) { this.startsOn = startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public void setEndsOn(LocalDate endsOn) { this.endsOn = endsOn; }
    public Instant getNextRunAt() { return nextRunAt; }
    public void setNextRunAt(Instant nextRunAt) { this.nextRunAt = nextRunAt; }
    public Instant getLastRunAt() { return lastRunAt; }
    public void setLastRunAt(Instant lastRunAt) { this.lastRunAt = lastRunAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void touch() { this.updatedAt = Instant.now(); }
    public long getVersion() { return version; }
}
