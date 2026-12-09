package com.jobagent.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.jobagent.config.AppProperties;

/**
 * Generation via l'API Claude (SDK officiel Anthropic), sortie structuree validee par schema.
 * La cle est lue dans ANTHROPIC_API_KEY par le SDK ; elle n'est jamais journalisee ni transmise au modele.
 */
public class AnthropicLlmClient implements LlmClient {
    private final AnthropicClient client;
    private final String model;

    public AnthropicLlmClient(AppProperties props) {
        this.client = AnthropicOkHttpClient.fromEnv();
        this.model = props.ai().anthropicModel();
    }

    @Override public String provider() { return "anthropic"; }

    @Override public String model() { return model; }

    @Override
    public boolean configured() {
        String key = System.getenv("ANTHROPIC_API_KEY");
        return key != null && !key.isBlank();
    }

    @Override
    public LlmResult generate(GenerationInput input) {
        StructuredMessageCreateParams<GeneratedDraft> params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .system(Prompts.SYSTEM)
                .addUserMessage(Prompts.user(input))
                .outputConfig(GeneratedDraft.class)
                // Repli cote serveur si le modele refuse la requete (stop_reason "refusal").
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .build();
        try {
            var response = client.beta().messages().create(params);
            String stop = response.stopReason().map(Object::toString).orElse("");
            if (stop.contains("refusal")) throw new LlmException("Le modele a refuse la demande");
            if (stop.contains("max_tokens")) throw new LlmException("Reponse du modele tronquee");
            GeneratedDraft draft = response.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(typed -> typed.text())
                    .findFirst()
                    .orElseThrow(() -> new LlmException("Reponse du modele vide"));
            String usedModel = response.model().toString();
            return new LlmResult(draft, usedModel, response.usage().inputTokens(), response.usage().outputTokens());
        } catch (RateLimitException e) {
            throw new LlmException("Limite de debit du fournisseur IA atteinte, reessayez plus tard", e);
        } catch (AnthropicServiceException e) {
            throw new LlmException("Erreur du fournisseur IA (HTTP " + e.statusCode() + ")", e);
        }
    }
}
