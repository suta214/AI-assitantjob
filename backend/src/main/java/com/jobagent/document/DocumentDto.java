package com.jobagent.document;

import java.time.Instant;
import java.util.UUID;

public record DocumentDto(UUID id, DocumentType type, String filename, String mimeType, long size, int version,
                          String checksum, Instant createdAt, String language) {
    public static DocumentDto of(Document d) {
        return new DocumentDto(d.getId(), d.getType(), d.getFilename(), d.getMimeType(), d.getSizeBytes(),
                d.getVersion(), d.getChecksum(), d.getCreatedAt(), d.getLanguage());
    }
}
