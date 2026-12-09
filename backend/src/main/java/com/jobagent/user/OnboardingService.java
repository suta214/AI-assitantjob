package com.jobagent.user;

import com.jobagent.profile.ProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** L'onboarding est termine des que le consentement au traitement est donne et le profil enregistre. */
@Service
public class OnboardingService {
    private final UserRepository users;
    private final ConsentRepository consents;
    private final ProfileRepository profiles;

    public OnboardingService(UserRepository users, ConsentRepository consents, ProfileRepository profiles) {
        this.users = users;
        this.consents = consents;
        this.profiles = profiles;
    }

    @Transactional
    public void refresh(UUID userId) {
        users.findById(userId).ifPresent(u -> {
            boolean consent = consents.findById(userId).map(Consent::isDataProcessing).orElse(false);
            boolean profile = profiles.findByUserId(userId).map(p -> p.isSavedOnce()).orElse(false);
            u.setOnboardingCompleted(consent && profile);
        });
    }
}
