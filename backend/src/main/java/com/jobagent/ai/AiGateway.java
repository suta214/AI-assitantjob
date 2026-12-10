package com.jobagent.ai;

import com.jobagent.config.AppProperties;
import com.jobagent.user.ConsentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Point d'entree unique vers l'IA. Avant chaque appel il verifie, dans l'ordre : le consentement IA, la
 * politique de donnees du fournisseur (aucune donnee personnelle vers une offre gratuite), le plafond de depense
 * mensuel et le quota quotidien par utilisateur. Si une regle bloque, ou si le fournisseur echoue, il se replie sur
 * la generation par modeles de texte (sans IA) et explique pourquoi. Chaque appel est journalise avec son cout estime.
 */
@Service
public class AiGateway {
    private static final Logger log = LoggerFactory.getLogger(AiGateway.class);
    /** Fournisseurs facturés à l'usage : jamais appelés sans plafond et sans prix configurés. */
    private static final Set<String> PAID = Set.of("anthropic", "openai");

    public record Outcome(LlmResult result, String provider, boolean fallback, String notice) {}

    public record Status(String provider, String model, boolean active, boolean paid, boolean personalDataAllowed,
                         boolean aiConsent, int dailyLimit, long callsToday, Double monthlyBudgetUsd,
                         Double spentThisMonthUsd, String notice) {}

    private final LlmClient primary;
    private final LlmClient template = new TemplateLlmClient();
    private final AiUsageRepository usage;
    private final ConsentService consents;
    private final AppProperties.Ai config;
    private final Clock clock;

    @Autowired
    public AiGateway(LlmClient primary, AiUsageRepository usage, ConsentService consents, AppProperties props) {
        this(primary, usage, consents, props, Clock.systemUTC());
    }

    AiGateway(LlmClient primary, AiUsageRepository usage, ConsentService consents, AppProperties props, Clock clock) {
        this.primary = primary;
        this.usage = usage;
        this.consents = consents;
        this.config = props.ai();
        this.clock = clock;
    }

    /**
     * Genere un brouillon. {@code personalData} indique que l'entree contient des donnees du profil :
     * elles ne partent vers le fournisseur que si sa politique le permet et que l'utilisateur a consenti.
     */
    public Outcome generate(UUID userId, String purpose, GenerationInput input, boolean personalData) {
        String reason = blockReason(userId, personalData);
        if (reason == null && !isTemplate()) {
            try {
                LlmResult r = primary.generate(input);
                usage.save(new AiUsage(userId, purpose, primary.provider(), r.modelVersion(), r.inputTokens(),
                        r.outputTokens(), true, cost(r.inputTokens(), r.outputTokens()), null));
                return new Outcome(r, primary.provider(), false, null);
            } catch (LlmException e) {
                log.warn("Echec du fournisseur IA {} ({}) : repli sur les modeles de texte", primary.provider(), e.getMessage());
                reason = "Le fournisseur d'IA n'a pas répondu correctement (" + e.getMessage() + ")";
                usage.save(new AiUsage(userId, purpose, primary.provider(), primary.model(), 0, 0, false, BigDecimal.ZERO, reason));
            }
        }
        LlmResult r = template.generate(input);
        String notice = reason == null ? null : reason + " : texte rédigé à partir d'un modèle, sans IA.";
        usage.save(new AiUsage(userId, purpose, "template", r.modelVersion(), 0, 0, true, BigDecimal.ZERO, reason));
        return new Outcome(r, "template", !isTemplate(), notice);
    }

    /** Resultat d'une conversation : reponse de l'IA, ou raison du passage en mode guide (result nul). */
    public record ChatOutcome(ChatResult result, String notice) {}

    /** Conversation de l'assistant : memes regles que la redaction (consentement, donnees personnelles, budget, quota). */
    public ChatOutcome chat(UUID userId, String system, java.util.List<ChatTurn> turns, java.util.Map<String, Object> schema,
                            boolean personalData) {
        return chat(userId, "ASSISTANT", system, turns, schema, personalData);
    }

    /** Meme appel, avec l objet enregistre dans le suivi de consommation (ex. SOURCE_EXTRACTION). */
    public ChatOutcome chat(UUID userId, String purpose, String system, java.util.List<ChatTurn> turns,
                            java.util.Map<String, Object> schema, boolean personalData) {
        if (isTemplate()) return new ChatOutcome(null, null);
        String reason = blockReason(userId, personalData);
        if (reason != null) return new ChatOutcome(null, reason);
        try {
            ChatResult r = primary.chat(system, turns, schema);
            usage.save(new AiUsage(userId, purpose, primary.provider(), r.modelVersion(), r.inputTokens(), r.outputTokens(),
                    true, cost(r.inputTokens(), r.outputTokens()), null));
            return new ChatOutcome(r, null);
        } catch (LlmException e) {
            log.warn("Assistant : echec du fournisseur IA {} ({})", primary.provider(), e.getMessage());
            String why = "L'IA n'a pas répondu (" + e.getMessage() + ")";
            usage.save(new AiUsage(userId, purpose, primary.provider(), primary.model(), 0, 0, false, BigDecimal.ZERO, why));
            return new ChatOutcome(null, why);
        }
    }

    /** Raison pour laquelle le fournisseur ne serait pas appele maintenant, ou null s'il peut l'etre. */
    String blockReason(UUID userId, boolean personalData) {
        if (isTemplate()) return null;
        if (userId != null && !consents.get(userId).isAiProcessing()) {
            return "Vous n'avez pas donné votre consentement au traitement par IA";
        }
        if (personalData && !personalDataAllowed()) {
            return "Le fournisseur " + label() + " ne reçoit pas vos données personnelles (offre gratuite)";
        }
        if (paid()) {
            if (config.monthlyBudgetUsd() <= 0) return "Aucun budget IA autorisé (plafond mensuel à 0)";
            if (config.priceInputPerMtok() <= 0 && config.priceOutputPerMtok() <= 0) {
                return "Prix du modèle non configurés : le plafond de dépense ne peut pas être contrôlé";
            }
            if (spentThisMonth().doubleValue() >= config.monthlyBudgetUsd()) {
                return "Plafond mensuel de dépense IA atteint";
            }
        }
        if (userId != null && config.dailyCallsPerUser() >= 0
                && usage.providerCallsSince(userId, startOfDay()) >= config.dailyCallsPerUser()) {
            return "Limite quotidienne de " + config.dailyCallsPerUser() + " appels IA atteinte";
        }
        return null;
    }

    public Status status(UUID userId, boolean admin) {
        boolean consent = consents.get(userId).isAiProcessing();
        String notice = blockReason(userId, true);
        return new Status(primary.provider(), primary.model(), !isTemplate(), paid(), personalDataAllowed(), consent,
                config.dailyCallsPerUser(), usage.providerCallsSince(userId, startOfDay()),
                admin && paid() ? config.monthlyBudgetUsd() : null,
                admin ? spentThisMonth().setScale(4, RoundingMode.HALF_UP).doubleValue() : null,
                notice);
    }

    boolean isTemplate() { return "template".equals(primary.provider()); }

    /** Gemini et Ollama ne coutent rien tant qu'aucun prix n'est configure ; Claude et OpenAI sont toujours payants. */
    boolean paid() {
        return PAID.contains(primary.provider())
                || (!isTemplate() && (config.priceInputPerMtok() > 0 || config.priceOutputPerMtok() > 0));
    }

    boolean personalDataAllowed() {
        if (isTemplate()) return true;
        if (config.personalDataAllowed() != null) return config.personalDataAllowed();
        return !"gemini".equals(primary.provider());
    }

    BigDecimal cost(long in, long out) {
        double usd = (in * config.priceInputPerMtok() + out * config.priceOutputPerMtok()) / 1_000_000d;
        return BigDecimal.valueOf(usd).setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal spentThisMonth() {
        LocalDate first = LocalDate.now(clock).withDayOfMonth(1);
        BigDecimal v = usage.costSince(first.atStartOfDay().toInstant(ZoneOffset.UTC));
        return v == null ? BigDecimal.ZERO : v;
    }

    private Instant startOfDay() {
        return LocalDate.now(clock).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private String label() {
        String p = primary.provider();
        return p.substring(0, 1).toUpperCase(Locale.ROOT) + p.substring(1);
    }
}
