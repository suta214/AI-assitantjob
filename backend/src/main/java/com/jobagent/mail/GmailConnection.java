package com.jobagent.mail;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "gmail_connections")
public class GmailConnection {
    @Id
    private UUID userId;
    private String email;
    @Column(columnDefinition = "TEXT")
    private String refreshTokenEnc;
    @Column(columnDefinition = "TEXT")
    private String accessTokenEnc;
    private Instant accessExpiresAt;
    private String scopes;
    private Instant connectedAt = Instant.now();

    protected GmailConnection() {}

    public GmailConnection(UUID userId, String email, String refreshTokenEnc, String scopes) {
        this.userId = userId;
        this.email = email;
        this.refreshTokenEnc = refreshTokenEnc;
        this.scopes = scopes;
    }

    public UUID getUserId() { return userId; }
    public String getEmail() { return email; }
    public String getRefreshTokenEnc() { return refreshTokenEnc; }
    public void setRefreshTokenEnc(String v) { this.refreshTokenEnc = v; }
    public String getAccessTokenEnc() { return accessTokenEnc; }
    public Instant getAccessExpiresAt() { return accessExpiresAt; }
    public String getScopes() { return scopes; }
    public Instant getConnectedAt() { return connectedAt; }

    public void setAccess(String enc, Instant expiresAt) {
        this.accessTokenEnc = enc;
        this.accessExpiresAt = expiresAt;
    }

    public boolean canRead() { return scopes != null && scopes.contains("gmail.readonly"); }
}
