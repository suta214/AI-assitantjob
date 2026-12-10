package com.jobagent.application;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Message lie a une candidature : reponse recue (saisie par l'utilisatrice) ou relance envoyee. */
@Entity
@Table(name = "messages")
public class Message {
    public enum Direction { INBOUND, OUTBOUND }
    public enum Classification { ACKNOWLEDGEMENT, REJECTION, INTERVIEW, INFO_REQUEST, OTHER }

    @Id
    private UUID id = UUID.randomUUID();
    private UUID applicationId;
    private UUID userId;
    private String externalId;
    @Enumerated(EnumType.STRING)
    private Direction direction;
    private String kind;
    private String subject;
    @Column(columnDefinition = "TEXT")
    private String snippet;
    private Instant receivedAt;
    @Enumerated(EnumType.STRING)
    private Classification suggestedClassification;
    @Enumerated(EnumType.STRING)
    private Classification classification;
    private boolean confirmed;
    private String idempotencyKey;
    private Instant createdAt = Instant.now();

    protected Message() {}

    public Message(UUID applicationId, UUID userId, Direction direction, String kind, String subject, String snippet,
                   Instant receivedAt) {
        this.applicationId = applicationId;
        this.userId = userId;
        this.direction = direction;
        this.kind = kind;
        this.subject = subject;
        this.snippet = snippet;
        this.receivedAt = receivedAt;
    }

    public UUID getId() { return id; }
    public UUID getApplicationId() { return applicationId; }
    public UUID getUserId() { return userId; }
    public Direction getDirection() { return direction; }
    public String getKind() { return kind; }
    public String getSubject() { return subject; }
    public String getSnippet() { return snippet; }
    public Instant getReceivedAt() { return receivedAt; }
    public Classification getSuggestedClassification() { return suggestedClassification; }
    public void setSuggestedClassification(Classification c) { this.suggestedClassification = c; }
    public Classification getClassification() { return classification; }
    public boolean isConfirmed() { return confirmed; }
    public void confirm(Classification c) { this.classification = c; this.confirmed = true; }
    public void setIdempotencyKey(String key) { this.idempotencyKey = key; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
}
