package com.jobagent.application;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, UUID> {
    List<Message> findByApplicationIdAndUserIdOrderByReceivedAtAsc(UUID applicationId, UUID userId);

    Optional<Message> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByApplicationIdAndDirection(UUID applicationId, Message.Direction direction);

    Optional<Message> findByIdempotencyKey(String key);

    boolean existsByApplicationIdAndExternalId(UUID applicationId, String externalId);
}
