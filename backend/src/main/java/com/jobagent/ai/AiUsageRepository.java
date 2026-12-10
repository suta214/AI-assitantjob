package com.jobagent.ai;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public interface AiUsageRepository extends JpaRepository<AiUsage, UUID> {
    @Query("select count(u) from AiUsage u where u.userId = :userId and u.createdAt >= :since")
    long countSince(UUID userId, Instant since);

    /** Appels reellement adresses a un fournisseur IA (hors modeles de texte), pour le quota quotidien. */
    @Query("select count(u) from AiUsage u where u.userId = :userId and u.createdAt >= :since"
            + " and u.provider is not null and u.provider <> 'template'")
    long providerCallsSince(UUID userId, Instant since);

    @Query("select count(u) from AiUsage u where u.createdAt >= :since")
    long countAllSince(Instant since);

    @Query("select coalesce(sum(u.inputTokens + u.outputTokens), 0) from AiUsage u where u.createdAt >= :since")
    long tokensSince(Instant since);

    @Query("select coalesce(sum(u.estimatedCostUsd), 0) from AiUsage u where u.createdAt >= :since")
    BigDecimal costSince(Instant since);
}
