package com.jobagent.matching;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MatchRepository extends JpaRepository<Match, UUID> {
    Optional<Match> findByUserIdAndJobId(UUID userId, UUID jobId);

    List<Match> findByUserId(UUID userId);

    @Query("""
            select m from Match m, JobOffer j where m.jobId = j.id and m.userId = :userId
              and (:q is null or lower(j.title) like :q or lower(j.company) like :q or lower(j.location) like :q)
              and (:country is null or j.country = :country)
              and (:family is null or j.family = :family)
              and (:minScore is null or m.score >= :minScore)
              and (:visa is null or j.visaStatus = :visa)
              and (:decision is null or m.decision = :decision)
              and (:saved is null or m.saved = :saved)
              and (:includeExpired = true or j.expired = false)
              and (:includeArchived = true or m.archived = false or m.saved = true)""")
    Page<Match> search(UUID userId, String q, String country, com.jobagent.job.OpportunityFamily family, Integer minScore, com.jobagent.job.VisaStatus visa,
                       Decision decision, Boolean saved, boolean includeExpired, boolean includeArchived, Pageable pageable);

    @Query("select count(m) from Match m where m.userId = :userId")
    long countByUser(UUID userId);

    @Query("select count(m) from Match m where m.userId = :userId and m.createdAt >= :since")
    long countNewSince(UUID userId, Instant since);

    @Query("""
            select m from Match m where m.userId = :userId and m.decision = com.jobagent.matching.Decision.PREPARE
              and m.archived = false and m.eligibility <> com.jobagent.matching.Eligibility.BLOCKED
              and not exists (select a.id from Application a where a.userId = m.userId and a.jobId = m.jobId)
            order by m.score desc""")
    List<Match> findPreparable(UUID userId, Pageable pageable);
}
