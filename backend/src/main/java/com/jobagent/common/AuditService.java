package com.jobagent.common;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/** Journal d'audit : toute transition et action sensible est tracee (sans contenu prive). */
@Service
public class AuditService {
    private final AuditRepository repo;

    public AuditService(AuditRepository repo) { this.repo = repo; }

    @Transactional(propagation = Propagation.REQUIRED)
    public void record(UUID userId, String action, String entityType, UUID entityId, Map<String, ?> metadata) {
        repo.save(new AuditEvent(userId, action, entityType, entityId, metadata == null ? null : Json.write(metadata)));
    }

    public void record(UUID userId, String action) {
        record(userId, action, null, null, null);
    }
}
