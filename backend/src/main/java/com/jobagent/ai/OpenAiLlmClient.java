package com.jobagent.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.jobagent.common.Json;
import com.jobagent.config.AppProperties;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Generation via l'API OpenAI (Chat Completions) avec sortie structuree stricte. Cle lue dans OPENAI_API_KEY ;
 * le modele doit etre choisi explicitement (JOBAGENT_OPENAI_MODEL), aucun modele payant n'est choisi par defaut.
 */
public class OpenAiLlmClient implements LlmClient {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String baseUrl;
    private final String model;
    private final String apiKey;

    public OpenAiLlmClient(AppProperties props, String apiKey) {
        this.baseUrl = props.ai().openaiUrl().replaceAll("/+$", "");
        this.model = props.ai().openaiModel();
        this.apiKey = apiKey;
    }

    @Override public String provider() { return "openai"; }

    @Override public String model() { return model; }

    @Override
    public boolean configured() {
        return apiKey != null && !apiKey.isBlank() && model != null && !model.isBlank();
    }

    @Override
    public LlmResult generate(GenerationInput input) {
        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(Map.of("role", "system", "content", Prompts.SYSTEM),
                        Map.of("role", "user", "content", Prompts.user(input))),
                "response_format", Map.of("type", "json_schema", "json_schema",
                        Map.of("name", "application_draft", "strict", true, "schema", DraftSchema.schema(true))));
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofMinutes(3))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(Json.write(body))).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 429) throw new LlmException("Quota du fournisseur IA atteint (OpenAI), reessayez plus tard");
            if (res.statusCode() >= 400) throw new LlmException("Erreur du fournisseur IA OpenAI (HTTP " + res.statusCode() + ")");
            JsonNode root = Json.MAPPER.readTree(res.body());
            JsonNode choice = root.path("choices").path(0);
            JsonNode message = choice.path("message");
            if (message.hasNonNull("refusal")) throw new LlmException("Le modele a refuse la demande");
            if ("length".equals(choice.path("finish_reason").asText())) throw new LlmException("Reponse du modele tronquee");
            String content = message.path("content").asText("");
            if (content.isBlank()) throw new LlmException("Reponse du modele vide");
            GeneratedDraft draft = Json.MAPPER.readValue(content, GeneratedDraft.class);
            JsonNode usage = root.path("usage");
            return new LlmResult(draft, "openai:" + root.path("model").asText(model),
                    usage.path("prompt_tokens").asLong(0), usage.path("completion_tokens").asLong(0));
        } catch (LlmException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Generation interrompue", e);
        } catch (Exception e) {
            throw new LlmException("Fournisseur IA OpenAI injoignable ou reponse invalide", e);
        }
    }
}
