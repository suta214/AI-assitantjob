package com.jobagent.common;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_events")
public class AuditEvent {
    @Id
    private UUID id = UUID.randomUUID();
    private UUID userId;
    private String action;
    private String entityType;
    private UUID entityId;
    private Instant occurredAt = Instant.now();
    @Column(columnDefinition = "TEXT")
    private String metadata;

    protected AuditEvent() {}

    public AuditEvent(UUID userId, String action, String entityType, UUID entityId, String metadata) {
        this.userId = userId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.metadata = metadata;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getAction() { return action; }
    public String getEntityType() { return entityType; }
    public UUID getEntityId() { return entityId; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getMetadata() { return metadata; }
}
