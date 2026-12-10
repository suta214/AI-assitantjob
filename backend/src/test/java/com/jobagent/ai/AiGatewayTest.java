package com.jobagent.ai;

import com.jobagent.config.AppProperties;
import com.jobagent.user.Consent;
import com.jobagent.user.ConsentService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Regles de la passerelle IA : consentement, donnees personnelles, plafond, quota, repli. Aucun appel reseau. */
class AiGatewayTest {
    private static final UUID USER = UUID.randomUUID();
    private static final GenerationInput INPUT = new GenerationInput(
            "{\"fullName\":\"Candidate Fictive\",\"skills\":[{\"name\":\"Java\"}]}", "Dev Java", "Fictive SA", "Rabat", "Java", "fr");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);

    private final AiUsageRepository usage = mock(AiUsageRepository.class);
    private final ConsentService consents = mock(ConsentService.class);

    /** Faux fournisseur qui compte ses appels (ou echoue). */
    static final class FakeClient implements LlmClient {
        final String provider;
        final boolean fail;
        final AtomicInteger calls = new AtomicInteger();
        FakeClient(String provider, boolean fail) { this.provider = provider; this.fail = fail; }
        @Override public String provider() { return provider; }
        @Override public String model() { return provider + "-model"; }
        @Override public boolean configured() { return true; }
        @Override public LlmResult generate(GenerationInput in) {
            calls.incrementAndGet();
            if (fail) throw new LlmException("HTTP 500");
            GeneratedDraft d = new GeneratedDraft("fr", "Lettre IA", "Objet IA", "Mail IA", "CV IA", List.of(), List.of(), List.of(), List.of());
            return new LlmResult(d, provider + ":v1", 1_000_000, 500_000);
        }
    }

    private AiGateway gateway(LlmClient client, double budget, double priceIn, double priceOut, Boolean personal) {
        AppProperties.Ai ai = new AppProperties.Ai(client.provider(), "m", "u", "m", 30, "gemini-x", "u", "gpt-x", "u",
                budget, priceIn, priceOut, personal);
        AppProperties props = new AppProperties(null, null, null, ai, null, null, null, null);
        return new AiGateway(client, usage, consents, props, CLOCK);
    }

    private void consent(boolean ai) {
        Consent c = new Consent(USER);
        c.update(true, ai, false);
        when(consents.get(USER)).thenReturn(c);
        when(usage.costSince(any())).thenReturn(BigDecimal.ZERO);
    }

    @Test
    void sansIaLesModelesDeTexteSontUtilisesSansAvertissement() {
        consent(false);
        AiGateway.Outcome o = gateway(new TemplateLlmClient(), 0, 0, 0, null).generate(USER, "DRAFT", INPUT, true);
        assertThat(o.provider()).isEqualTo("template");
        assertThat(o.fallback()).isFalse();
        assertThat(o.notice()).isNull();
    }

    @Test
    void geminiGratuitNeRecoitPasLesDonneesPersonnellesMaisRecoitLesTextesPublics() {
        consent(true);
        FakeClient gemini = new FakeClient("gemini", false);
        AiGateway g = gateway(gemini, 0, 0, 0, null);
        AiGateway.Outcome perso = g.generate(USER, "DRAFT", INPUT, true);
        assertThat(gemini.calls).hasValue(0);
        assertThat(perso.fallback()).isTrue();
        assertThat(perso.notice()).contains("ne reçoit pas vos données personnelles");
        AiGateway.Outcome publicText = g.generate(USER, "EXTRACT", INPUT, false);
        assertThat(gemini.calls).hasValue(1);
        assertThat(publicText.provider()).isEqualTo("gemini");
        assertThat(publicText.result().draft().coverLetter()).isEqualTo("Lettre IA");
    }

    @Test
    void sansConsentementIaAucunAppel() {
        consent(false);
        FakeClient ollama = new FakeClient("ollama", false);
        AiGateway.Outcome o = gateway(ollama, 0, 0, 0, null).generate(USER, "DRAFT", INPUT, true);
        assertThat(ollama.calls).hasValue(0);
        assertThat(o.notice()).contains("consentement");
    }

    @Test
    void unFournisseurPayantSansPlafondOuSansPrixNEstJamaisAppele() {
        consent(true);
        FakeClient claude = new FakeClient("anthropic", false);
        assertThat(gateway(claude, 0, 5, 25, null).generate(USER, "DRAFT", INPUT, true).notice()).contains("plafond mensuel à 0");
        assertThat(gateway(claude, 10, 0, 0, null).generate(USER, "DRAFT", INPUT, true).notice()).contains("Prix du modèle");
        assertThat(claude.calls).hasValue(0);
    }

    @Test
    void plafondMensuelAtteintBloqueLesAppels() {
        consent(true);
        when(usage.costSince(any())).thenReturn(new BigDecimal("10.00"));
        FakeClient openai = new FakeClient("openai", false);
        AiGateway.Outcome o = gateway(openai, 10, 1, 4, null).generate(USER, "DRAFT", INPUT, true);
        assertThat(openai.calls).hasValue(0);
        assertThat(o.notice()).contains("Plafond mensuel");
    }

    @Test
    void appelAutoriseJournaliseLeCoutEstime() {
        consent(true);
        FakeClient openai = new FakeClient("openai", false);
        AiGateway g = gateway(openai, 10, 1, 4, null);
        AiGateway.Outcome o = g.generate(USER, "DRAFT", INPUT, true);
        assertThat(o.provider()).isEqualTo("openai");
        assertThat(o.fallback()).isFalse();
        // 1 M jetons en entree a 1 $ + 0,5 M en sortie a 4 $ = 3 $
        assertThat(g.cost(1_000_000, 500_000)).isEqualByComparingTo("3");
        verify(usage).save(argThat(u -> "openai".equals(u.getProvider()) && u.isSuccess()
                && u.getEstimatedCostUsd().compareTo(new BigDecimal("3")) == 0));
    }

    @Test
    void quotaQuotidienAtteint() {
        consent(true);
        when(usage.providerCallsSince(any(), any())).thenReturn(30L);
        FakeClient ollama = new FakeClient("ollama", false);
        AiGateway.Outcome o = gateway(ollama, 0, 0, 0, null).generate(USER, "DRAFT", INPUT, true);
        assertThat(ollama.calls).hasValue(0);
        assertThat(o.notice()).contains("Limite quotidienne de 30");
    }

    @Test
    void echecDuFournisseurRepliSurLesModeles() {
        consent(true);
        FakeClient ollama = new FakeClient("ollama", true);
        AiGateway.Outcome o = gateway(ollama, 0, 0, 0, null).generate(USER, "DRAFT", INPUT, true);
        assertThat(ollama.calls).hasValue(1);
        assertThat(o.provider()).isEqualTo("template");
        assertThat(o.fallback()).isTrue();
        assertThat(o.notice()).contains("n'a pas répondu correctement");
        verify(usage).save(argThat(u -> "ollama".equals(u.getProvider()) && !u.isSuccess()));
    }

    @Test
    void geminiPayantAutoriseExplicitementLesDonneesPersonnelles() {
        consent(true);
        FakeClient gemini = new FakeClient("gemini", false);
        AiGateway.Outcome o = gateway(gemini, 5, 0.3, 2.5, true).generate(USER, "DRAFT", INPUT, true);
        assertThat(gemini.calls).hasValue(1);
        assertThat(o.provider()).isEqualTo("gemini");
    }
}
