package com.jobagent.ai;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Suivi de la consommation IA : appels, jetons, cout estime et replis (quotas, plafond, confidentialite). */
@Entity
@Table(name = "ai_usage")
public class AiUsage {
    @Id
    private UUID id = UUID.randomUUID();
    private UUID userId;
    private String purpose;
    private String provider;
    private String model;
    private long inputTokens;
    private long outputTokens;
    private boolean success;
    @Column(name = "estimated_cost_usd")
    private BigDecimal estimatedCostUsd = BigDecimal.ZERO;
    private String fallbackReason;
    private Instant createdAt = Instant.now();

    protected AiUsage() {}

    public AiUsage(UUID userId, String purpose, String provider, String model, long inputTokens, long outputTokens,
                   boolean success, BigDecimal estimatedCostUsd, String fallbackReason) {
        this.userId = userId;
        this.purpose = purpose;
        this.provider = provider;
        this.model = model == null ? "inconnu" : (model.length() > 80 ? model.substring(0, 80) : model);
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.success = success;
        this.estimatedCostUsd = estimatedCostUsd == null ? BigDecimal.ZERO : estimatedCostUsd;
        this.fallbackReason = fallbackReason == null || fallbackReason.length() <= 200 ? fallbackReason : fallbackReason.substring(0, 200);
    }

    public String getProvider() { return provider; }
    public boolean isSuccess() { return success; }
    public String getFallbackReason() { return fallbackReason; }
    public BigDecimal getEstimatedCostUsd() { return estimatedCostUsd; }
}
