package com.jobagent.matching;

import com.jobagent.job.JobOffer;
import com.jobagent.job.JobOfferRepository;
import com.jobagent.profile.PreferenceData;
import com.jobagent.profile.PreferenceService;
import com.jobagent.profile.ProfileData;
import com.jobagent.profile.ProfileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

@Service
public class MatchService {
    private static final Logger log = LoggerFactory.getLogger(MatchService.class);
    private final MatchRepository matches;
    private final JobOfferRepository jobs;
    private final ProfileService profiles;
    private final PreferenceService preferences;

    public MatchService(MatchRepository matches, JobOfferRepository jobs, ProfileService profiles,
                        PreferenceService preferences) {
        this.matches = matches;
        this.jobs = jobs;
        this.profiles = profiles;
        this.preferences = preferences;
    }

    @Transactional
    public Match compute(UUID userId, JobOffer job) {
        return compute(userId, job, profiles.get(userId), preferences.get(userId));
    }

    @Transactional
    public Match compute(UUID userId, JobOffer job, ProfileData profile, PreferenceData prefs) {
        return compute(userId, job, profile, prefs, null);
    }

    /**
     * @param archiveBelow seuil de la campagne qui a trouve l offre : il remplace le seuil global des preferences
     *                     pour l archivage automatique (null : seuil global).
     */
    @Transactional
    public Match compute(UUID userId, JobOffer job, ProfileData profile, PreferenceData prefs, Integer archiveBelow) {
        Match m = matches.findByUserIdAndJobId(userId, job.getId()).orElseGet(() -> new Match(userId, job.getId()));
        boolean isNew = m.getComputedAt() == null;
        m.apply(Scorer.score(profile, prefs, job));
        // Score insuffisant : archivage automatique a la creation, modifiable par l'utilisatrice.
        boolean low = archiveBelow == null ? m.getDecision() == Decision.ARCHIVE : m.getScore() < archiveBelow;
        if (isNew && low) m.setArchived(true);
        if (!isNew && archiveBelow != null && !low && m.isArchived() && !m.isSaved()) m.setArchived(false);
        return matches.save(m);
    }

    /** Recalcul de tous les scores apres modification du profil ou des preferences. */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void onCandidateChanged(ProfileService.CandidateChanged event) {
        UUID userId = event.userId();
        ProfileData profile = profiles.get(userId);
        PreferenceData prefs = preferences.get(userId);
        int n = 0;
        for (Match m : matches.findByUserId(userId)) {
            JobOffer job = jobs.findById(m.getJobId()).orElse(null);
            if (job == null) continue;
            boolean archived = m.isArchived();
            m.apply(Scorer.score(profile, prefs, job));
            m.setArchived(archived);
            n++;
        }
        log.debug("{} scores recalcules", n);
    }
}
