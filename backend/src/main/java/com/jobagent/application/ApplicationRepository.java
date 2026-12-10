package com.jobagent.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {
    Optional<Application> findByIdAndUserId(UUID id, UUID userId);

    List<Application> findByStatusInAndThreadIdNotNull(Collection<ApplicationStatus> statuses);

    Optional<Application> findByUserIdAndJobId(UUID userId, UUID jobId);

    List<Application> findByUserIdAndJobIdIn(UUID userId, Collection<UUID> jobIds);

    List<Application> findByUserId(UUID userId);

    Page<Application> findByUserId(UUID userId, Pageable pageable);

    Page<Application> findByUserIdAndStatusIn(UUID userId, Collection<ApplicationStatus> statuses, Pageable pageable);

    List<Application> findByUserIdAndStatusIn(UUID userId, Collection<ApplicationStatus> statuses);

    long countByUserIdAndStatusIn(UUID userId, Collection<ApplicationStatus> statuses);

    @Query("select count(a) from Application a where a.userId = :userId and a.sentAt is not null")
    long countSent(UUID userId);

    @Query("select count(a) from Application a where a.userId = :userId and a.sentAt >= :since")
    long countSentByUserSince(UUID userId, Instant since);

    @Query("select count(a) from Application a where a.sentAt >= :since")
    long countSentSince(Instant since);

    /**
     * Verrou d'envoi atomique : une seule requete peut faire passer le dossier en SENDING.
     * Un double clic (meme cle ou cle differente) ne peut donc jamais produire deux envois.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Application a set a.status = com.jobagent.application.ApplicationStatus.SENDING,
                   a.idempotencyKey = :key, a.sendAttemptedAt = :now, a.sendError = null, a.rowVersion = a.rowVersion + 1
             where a.id = :id and a.userId = :userId
               and (a.status = com.jobagent.application.ApplicationStatus.APPROVED
                    or a.status = com.jobagent.application.ApplicationStatus.FAILED)""")
    int acquireSendLock(UUID id, UUID userId, String key, Instant now);
}
