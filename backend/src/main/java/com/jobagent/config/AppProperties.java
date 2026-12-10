package com.jobagent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jobagent")
public record AppProperties(
        String publicUrl,
        Security security,
        Storage storage,
        Ai ai,
        Mail mail,
        Agent agent,
        Retention retention,
        Scheduler scheduler) {

    public record Security(String jwtSecret, int sessionHours, boolean secureCookies, String internalToken,
                           String encryptionKey, String adminEmail, boolean logResetLinks) {}

    public record Storage(String path, long maxFileBytes) {}

    /**
     * Fournisseur IA interchangeable. Les prix (USD par million de jetons) servent a estimer la depense et a
     * appliquer le plafond mensuel : un fournisseur payant sans prix ni plafond n'est jamais appele.
     * personalDataAllowed : null = valeur par defaut du fournisseur (faux pour Gemini, offre gratuite).
     */
    public record Ai(String provider, String anthropicModel, String ollamaUrl, String ollamaModel,
                     int dailyCallsPerUser, String geminiModel, String geminiUrl, String openaiModel, String openaiUrl,
                     double monthlyBudgetUsd, double priceInputPerMtok, double priceOutputPerMtok,
                     Boolean personalDataAllowed) {}

    public record Mail(String mode, String googleClientId, String googleClientSecret, String googleRedirectUri,
                       String fromSystem) {
        public boolean gmailMode() { return "GMAIL".equalsIgnoreCase(mode); }
        public boolean googleConfigured() {
            return googleClientId != null && !googleClientId.isBlank()
                    && googleClientSecret != null && !googleClientSecret.isBlank();
        }
    }

    public record Agent(int runTimeoutMinutes, int maxPreparePerRun) {}

    public record Retention(int offerDays, int technicalLogDays) {}

    public record Scheduler(boolean enabled) {}
}
