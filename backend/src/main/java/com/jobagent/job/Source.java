package com.jobagent.job;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sources")
public class Source {
    public static final UUID MANUAL_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Id
    private UUID id = UUID.randomUUID();
    private String name;
    @Enumerated(EnumType.STRING)
    private SourceType type;
    private String baseUrl;
    private boolean enabled = true;
    @Column(columnDefinition = "TEXT")
    private String termsNote;
    private Instant lastSync;
    private String lastError;
    private Instant createdAt = Instant.now();
    @Enumerated(EnumType.STRING)
    private OpportunityFamily family = OpportunityFamily.JOB;
    /** Source officielle (universite, organisme de financement, administration) : prioritaire. */
    private boolean official;

    public OpportunityFamily getFamily() { return family; }
    public void setFamily(OpportunityFamily family) { this.family = family; }
    public boolean isOfficial() { return official; }
    public void setOfficial(boolean official) { this.official = official; }

    protected Source() {}

    public Source(String name, SourceType type, String baseUrl, String termsNote, boolean enabled) {
        this.name = name;
        this.type = type;
        this.baseUrl = baseUrl;
        this.termsNote = termsNote;
        this.enabled = enabled;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public SourceType getType() { return type; }
    public String getBaseUrl() { return baseUrl; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getTermsNote() { return termsNote; }
    public void setTermsNote(String termsNote) { this.termsNote = termsNote; }
    public Instant getLastSync() { return lastSync; }
    public void setLastSync(Instant lastSync) { this.lastSync = lastSync; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
}
