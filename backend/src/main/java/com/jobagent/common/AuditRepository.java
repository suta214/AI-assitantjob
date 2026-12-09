package com.jobagent.common;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AuditRepository extends JpaRepository<AuditEvent, UUID> {
    List<AuditEvent> findByEntityIdAndUserIdOrderByOccurredAtAsc(UUID entityId, UUID userId);

    List<AuditEvent> findByUserIdOrderByOccurredAtAsc(UUID userId);

    @Modifying
    @Query("update AuditEvent a set a.userId = null where a.userId = :userId")
    void anonymize(UUID userId);

    @Modifying
    @Query("delete from AuditEvent a where a.occurredAt < :before and a.entityType is null")
    int deleteTechnicalBefore(Instant before);
}
