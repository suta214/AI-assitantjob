package com.jobagent.campaign;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Une execution (manuelle ou planifiee) d'une campagne : historique consultable par l'utilisateur. */
@Entity
@Table(name = "campaign_executions")
public class CampaignExecution {
    @Id
    private UUID id = UUID.randomUUID();
    private UUID campaignId;
    private UUID userId;
    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type")
    private TriggerType trigger;
    @Enumerated(EnumType.STRING)
    private ExecutionStatus status = ExecutionStatus.PENDING;
    private int criteriaVersion;
    private Instant startedAt = Instant.now();
    private Instant endedAt;
    private int foundCount;
    private int newCount;
    private String errorCode;
    private String summary;

    protected CampaignExecution() {}

    public CampaignExecution(Campaign c, TriggerType trigger) {
        this.campaignId = c.getId();
        this.userId = c.getUserId();
        this.trigger = trigger;
        this.criteriaVersion = c.getCriteriaVersion();
    }

    public UUID getId() { return id; }
    public UUID getCampaignId() { return campaignId; }
    public UUID getUserId() { return userId; }
    public TriggerType getTrigger() { return trigger; }
    public ExecutionStatus getStatus() { return status; }
    public void setStatus(ExecutionStatus status) { this.status = status; }
    public int getCriteriaVersion() { return criteriaVersion; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getEndedAt() { return endedAt; }
    public void setEndedAt(Instant endedAt) { this.endedAt = endedAt; }
    public int getFoundCount() { return foundCount; }
    public void setFoundCount(int foundCount) { this.foundCount = foundCount; }
    public int getNewCount() { return newCount; }
    public void setNewCount(int newCount) { this.newCount = newCount; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
}
