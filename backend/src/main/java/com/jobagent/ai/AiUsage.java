package com.jobagent.ai;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Suivi de la consommation IA (couts, quotas). */
@Entity
@Table(name = "ai_usage")
public class AiUsage {
    @Id
    private UUID id = UUID.randomUUID();
    private UUID userId;
    private String purpose;
    private String model;
    private long inputTokens;
    private long outputTokens;
    private boolean success;
    private Instant createdAt = Instant.now();

    protected AiUsage() {}

    public AiUsage(UUID userId, String purpose, String model, long inputTokens, long outputTokens, boolean success) {
        this.userId = userId;
        this.purpose = purpose;
        this.model = model;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.success = success;
    }
}
