package com.jobagent.campaign;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CampaignExecutionRepository extends JpaRepository<CampaignExecution, UUID> {
    Page<CampaignExecution> findByCampaignIdAndUserIdOrderByStartedAtDesc(UUID campaignId, UUID userId, Pageable page);

    java.util.Optional<CampaignExecution> findFirstByCampaignIdOrderByStartedAtDesc(UUID campaignId);

    boolean existsByCampaignIdAndStatusIn(UUID campaignId, Collection<ExecutionStatus> statuses);

    List<CampaignExecution> findByUserIdAndStatusIn(UUID userId, Collection<ExecutionStatus> statuses);

    List<CampaignExecution> findByStatusInAndStartedAtBefore(Collection<ExecutionStatus> statuses, Instant before);
}
