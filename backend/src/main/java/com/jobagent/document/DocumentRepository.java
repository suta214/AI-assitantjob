package com.jobagent.document;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<Document, UUID> {
    List<Document> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<Document> findByIdAndUserId(UUID id, UUID userId);

    List<Document> findByIdInAndUserId(Collection<UUID> ids, UUID userId);

    Optional<Document> findFirstByUserIdAndTypeOrderByVersionDesc(UUID userId, DocumentType type);

    List<Document> findByLanguageIsNull();

    @Query("select coalesce(max(d.version), 0) from Document d where d.userId = :userId and d.type = :type")
    int maxVersion(UUID userId, DocumentType type);
}
