package com.jobagent.job;

import java.time.Instant;
import java.util.UUID;

public record SourceDto(UUID id, String name, SourceType type, String baseUrl, boolean enabled, Instant lastSync,
                        String termsNote, String lastError, OpportunityFamily family, boolean official) {
    public static SourceDto of(Source s) {
        return new SourceDto(s.getId(), s.getName(), s.getType(), s.getBaseUrl(), s.isEnabled(), s.getLastSync(),
                s.getTermsNote(), s.getLastError(), s.getFamily(), s.isOfficial());
    }
}
