package com.jobagent.user;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "consents")
public class Consent {
    @Id
    private UUID userId;
    private boolean dataProcessing;
    private boolean aiProcessing;
    private boolean mailboxReading;
    private Instant updatedAt = Instant.now();

    protected Consent() {}

    public Consent(UUID userId) { this.userId = userId; }

    public UUID getUserId() { return userId; }
    public boolean isDataProcessing() { return dataProcessing; }
    public boolean isAiProcessing() { return aiProcessing; }
    public boolean isMailboxReading() { return mailboxReading; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void update(boolean data, boolean ai, boolean mailbox) {
        this.dataProcessing = data;
        this.aiProcessing = ai;
        this.mailboxReading = mailbox;
        this.updatedAt = Instant.now();
    }
}
