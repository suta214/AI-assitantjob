package com.jobagent.ai;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.UUID;

public interface AiUsageRepository extends JpaRepository<AiUsage, UUID> {
    @Query("select count(u) from AiUsage u where u.userId = :userId and u.createdAt >= :since")
    long countSince(UUID userId, Instant since);

    @Query("select count(u) from AiUsage u where u.createdAt >= :since")
    long countAllSince(Instant since);

    @Query("select coalesce(sum(u.inputTokens + u.outputTokens), 0) from AiUsage u where u.createdAt >= :since")
    long tokensSince(Instant since);
}
