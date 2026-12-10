package com.jobagent.document;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "documents")
public class Document {
    @Id
    private UUID id = UUID.randomUUID();
    private UUID userId;
    @Enumerated(EnumType.STRING)
    private DocumentType type;
    private String filename;
    private String mimeType;
    private long sizeBytes;
    private int version;
    private String storageKey;
    private String checksum;
    private Instant createdAt = Instant.now();
    private String language;

    protected Document() {}

    public Document(UUID userId, DocumentType type, String filename, String mimeType, long sizeBytes, int version,
                    String storageKey, String checksum) {
        this.userId = userId;
        this.type = type;
        this.filename = filename;
        this.mimeType = mimeType;
        this.sizeBytes = sizeBytes;
        this.version = version;
        this.storageKey = storageKey;
        this.checksum = checksum;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public DocumentType getType() { return type; }
    public String getFilename() { return filename; }
    public String getMimeType() { return mimeType; }
    public long getSizeBytes() { return sizeBytes; }
    public int getVersion() { return version; }
    public String getStorageKey() { return storageKey; }
    public String getChecksum() { return checksum; }
    public Instant getCreatedAt() { return createdAt; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
}
