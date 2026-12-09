package com.jobagent.profile;

import com.jobagent.common.AuditService;
import com.jobagent.user.OnboardingService;
import com.jobagent.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProfileService {
    /** Evenement publie apres modification du profil ou des preferences (recalcul des scores). */
    public record CandidateChanged(UUID userId) {}

    private final ProfileRepository repo;
    private final UserRepository users;
    private final AuditService audit;
    private final OnboardingService onboarding;
    private final ApplicationEventPublisher events;

    public ProfileService(ProfileRepository repo, UserRepository users, AuditService audit,
                          OnboardingService onboarding, ApplicationEventPublisher events) {
        this.repo = repo;
        this.users = users;
        this.audit = audit;
        this.onboarding = onboarding;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public ProfileData get(UUID userId) {
        return repo.findByUserId(userId).map(Profile::getData).orElseGet(() -> defaultProfile(userId));
    }

    @Transactional
    public ProfileData update(UUID userId, ProfileData data) {
        Profile p = repo.findByUserId(userId).orElseGet(() -> new Profile(userId, ProfileData.empty()));
        p.setData(data.normalized());
        p.setSavedOnce(true);
        repo.save(p);
        audit.record(userId, "PROFILE_UPDATED", "PROFILE", userId, null);
        onboarding.refresh(userId);
        events.publishEvent(new CandidateChanged(userId));
        return p.getData();
    }

    private ProfileData defaultProfile(UUID userId) {
        ProfileData empty = ProfileData.empty();
        return users.findById(userId).map(u -> new ProfileData(u.getFullName(), null, u.getEmail(), null, null, null,
                null, empty.skills(), empty.languages(), empty.experiences(), empty.education(), null,
                FactStatus.UNKNOWN, empty.availability(), empty.mobility(), empty.workAuthorizations(), null, null))
                .orElse(empty);
    }
}
