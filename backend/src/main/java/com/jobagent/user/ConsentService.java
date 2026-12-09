package com.jobagent.user;

import com.jobagent.common.ApiException;
import com.jobagent.common.AuditService;
import com.jobagent.common.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class ConsentService {
    public record ConsentDto(boolean dataProcessing, boolean aiProcessing, boolean mailboxReading, Instant updatedAt) {}

    private final ConsentRepository repo;
    private final AuditService audit;
    private final OnboardingService onboarding;

    public ConsentService(ConsentRepository repo, AuditService audit, OnboardingService onboarding) {
        this.repo = repo;
        this.audit = audit;
        this.onboarding = onboarding;
    }

    @Transactional(readOnly = true)
    public Consent get(UUID userId) {
        return repo.findById(userId).orElseGet(() -> new Consent(userId));
    }

    @Transactional
    public ConsentDto update(UUID userId, ConsentDto dto) {
        Consent c = repo.findById(userId).orElseGet(() -> new Consent(userId));
        c.update(dto.dataProcessing(), dto.aiProcessing(), dto.mailboxReading());
        repo.save(c);
        audit.record(userId, "CONSENT_UPDATED", "CONSENT", userId, Map.of(
                "dataProcessing", dto.dataProcessing(), "aiProcessing", dto.aiProcessing(),
                "mailboxReading", dto.mailboxReading()));
        onboarding.refresh(userId);
        return toDto(c);
    }

    public ConsentDto toDto(Consent c) {
        return new ConsentDto(c.isDataProcessing(), c.isAiProcessing(), c.isMailboxReading(), c.getUpdatedAt());
    }

    public void requireAi(UUID userId) {
        if (!get(userId).isAiProcessing()) {
            throw new ApiException(ErrorCode.CONSENT_REQUIRED,
                    "Le consentement au traitement par IA est requis pour generer un dossier");
        }
    }
}
