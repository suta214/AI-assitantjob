package com.jobagent.matching;

import com.jobagent.common.Json;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "matches")
public class Match {
    public record Explanation(List<Criterion> criteria, List<String> blockers, List<String> unknowns) {}

    @Id
    private UUID id = UUID.randomUUID();
    private UUID userId;
    private UUID jobId;
    private int score;
    @Enumerated(EnumType.STRING)
    private Decision decision;
    @Enumerated(EnumType.STRING)
    private Eligibility eligibility;
    @Column(columnDefinition = "TEXT")
    private String explanation;
    private String modelVersion;
    private boolean saved;
    private boolean archived;
    private Instant computedAt;
    private Instant createdAt = Instant.now();

    protected Match() {}

    public Match(UUID userId, UUID jobId) {
        this.userId = userId;
        this.jobId = jobId;
    }

    public void apply(MatchResult r) {
        this.score = r.score();
        this.decision = r.decision();
        this.eligibility = r.eligibility();
        this.explanation = Json.write(new Explanation(r.criteria(), r.blockers(), r.unknowns()));
        this.modelVersion = r.modelVersion();
        this.computedAt = Instant.now();
    }

    public Explanation explanation() {
        return Json.read(explanation, Explanation.class, new Explanation(List.of(), List.of(), List.of()));
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getJobId() { return jobId; }
    public int getScore() { return score; }
    public Decision getDecision() { return decision; }
    public Eligibility getEligibility() { return eligibility; }
    public String getModelVersion() { return modelVersion; }
    public boolean isSaved() { return saved; }
    public void setSaved(boolean saved) { this.saved = saved; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }
    public Instant getComputedAt() { return computedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
