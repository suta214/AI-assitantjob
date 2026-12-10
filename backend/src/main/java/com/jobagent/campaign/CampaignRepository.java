package com.jobagent.campaign;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Toutes les lectures sont filtrees par utilisateur : isolation stricte des donnees. */
public interface CampaignRepository extends JpaRepository<Campaign, UUID> {
    List<Campaign> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<Campaign> findByUserIdAndStatusNotOrderByCreatedAtDesc(UUID userId, CampaignStatus excluded);

    Optional<Campaign> findByIdAndUserId(UUID id, UUID userId);

    long countByUserId(UUID userId);

    long countByUserIdAndStatus(UUID userId, CampaignStatus status);

    /** Campagnes a executer (utilise par l'orchestrateur, etape S3). */
    List<Campaign> findByStatusInAndNextRunAtLessThanEqualOrderByNextRunAtAsc(Collection<CampaignStatus> statuses, Instant now);
}
