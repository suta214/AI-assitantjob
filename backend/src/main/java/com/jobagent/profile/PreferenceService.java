package com.jobagent.profile;

import com.jobagent.common.AuditService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class PreferenceService {
    private final PreferenceRepository repo;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

    public PreferenceService(PreferenceRepository repo, AuditService audit, ApplicationEventPublisher events) {
        this.repo = repo;
        this.audit = audit;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PreferenceData get(UUID userId) {
        return repo.findByUserId(userId).map(Preference::getData).orElse(PreferenceData.defaults());
    }

    @Transactional
    public PreferenceData update(UUID userId, PreferenceData data) {
        Preference p = repo.findByUserId(userId).orElseGet(() -> new Preference(userId));
        p.setData(data);
        repo.save(p);
        audit.record(userId, "PREFERENCES_UPDATED", "PREFERENCE", userId, null);
        events.publishEvent(new ProfileService.CandidateChanged(userId));
        return p.getData();
    }
}
