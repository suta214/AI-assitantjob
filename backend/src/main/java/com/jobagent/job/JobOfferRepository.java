package com.jobagent.job;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobOfferRepository extends JpaRepository<JobOffer, UUID> {
    Optional<JobOffer> findBySourceIdAndExternalId(UUID sourceId, String externalId);

    /** Doublon inter-sources : meme URL canonique, offre publique ou appartenant au meme utilisateur. */
    @Query("select j from JobOffer j where j.canonicalUrl = :url and (j.ownerUserId is null or j.ownerUserId = :userId)")
    List<JobOffer> findVisibleByCanonicalUrl(String url, UUID userId);

    @Query("select j from JobOffer j where j.canonicalUrl = :url and j.ownerUserId is null")
    List<JobOffer> findPublicByCanonicalUrl(String url);

    /** Meme offre publiee sur deux sites : meme intitule et meme entreprise, collectee recemment. */
    @Query("select j from JobOffer j where j.ownerUserId is null and lower(trim(j.title)) = :title and lower(trim(j.company)) = :company and j.collectedAt >= :since")
    List<JobOffer> findPublicSameOffer(String title, String company, Instant since);

    @Query("select j from JobOffer j where j.ownerUserId is null and j.collectedAt >= :since and j.expired = false")
    List<JobOffer> findRecentPublic(Instant since);

    @org.springframework.data.jpa.repository.Query("select j.id from JobOffer j where j.source.id = :sourceId and j.expired = false")
    List<UUID> findOpenIdsBySource(@org.springframework.data.repository.query.Param("sourceId") UUID sourceId);

    @Modifying
    @Query("update JobOffer j set j.expired = true where j.expired = false and j.expiresAt is not null and j.expiresAt < :now")
    int markExpired(Instant now);

    @Modifying
    @Query("""
            delete from JobOffer j where j.collectedAt < :before
              and not exists (select a.id from Application a where a.jobId = j.id)
              and not exists (select m.id from Match m where m.jobId = j.id and m.saved = true)""")
    int deleteStale(Instant before);
}
