package com.jobagent.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.jobagent.common.Json;
import com.jobagent.config.AppProperties;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Generation via l'API Gemini (Google AI Studio), sortie contrainte par schema JSON.
 * Offre gratuite : Google peut utiliser les contenus pour ameliorer ses produits, donc la passerelle
 * n'y envoie par defaut aucune donnee personnelle (voir {@link AiGateway}). Cle lue dans GEMINI_API_KEY.
 */
public class GeminiLlmClient implements LlmClient {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String baseUrl;
    private final String model;
    private final String apiKey;

    public GeminiLlmClient(AppProperties props, String apiKey) {
        this.baseUrl = props.ai().geminiUrl().replaceAll("/+$", "");
        this.model = props.ai().geminiModel();
        this.apiKey = apiKey;
    }

    @Override public String provider() { return "gemini"; }

    @Override public String model() { return model; }

    @Override
    public boolean configured() {
        return apiKey != null && !apiKey.isBlank() && model != null && !model.isBlank();
    }

    @Override
    public LlmResult generate(GenerationInput input) {
        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", Prompts.SYSTEM))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", Prompts.user(input))))),
                "generationConfig", Map.of(
                        "temperature", 0.3,
                        "maxOutputTokens", 8192,
                        "responseMimeType", "application/json",
                        "responseJsonSchema", DraftSchema.schema(false)));
        ChatResult r = call(body);
        try {
            return new LlmResult(Json.MAPPER.readValue(r.json(), GeneratedDraft.class), r.modelVersion(), r.inputTokens(), r.outputTokens());
        } catch (Exception e) {
            throw new LlmException("Reponse du fournisseur IA Gemini invalide", e);
        }
    }

    @Override
    public ChatResult chat(String system, List<ChatTurn> turns, Map<String, Object> jsonSchema) {
        List<Map<String, Object>> contents = new ArrayList<>();
        for (ChatTurn t : turns) {
            contents.add(Map.of("role", "assistant".equals(t.role()) ? "model" : "user", "parts", List.of(Map.of("text", t.content()))));
        }
        return call(Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", system))),
                "contents", contents,
                "generationConfig", Map.of(
                        "temperature", 0.4,
                        "maxOutputTokens", 8192,
                        "responseMimeType", "application/json",
                        "responseJsonSchema", jsonSchema)));
    }

    private ChatResult call(Map<String, Object> body) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/models/" + model + ":generateContent"))
                    .timeout(Duration.ofMinutes(2))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(Json.write(body))).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            // Surcharge passagere du service (503/500) : deux nouvelles tentatives espacees avant de passer au modele de texte.
            for (int attempt = 1; attempt <= 2 && (res.statusCode() == 503 || res.statusCode() == 500); attempt++) {
                Thread.sleep(1500L * attempt);
                res = http.send(req, HttpResponse.BodyHandlers.ofString());
            }
            if (res.statusCode() == 429) throw new LlmException("Quota du fournisseur IA atteint (Gemini), reessayez plus tard");
            if (res.statusCode() >= 400) throw new LlmException("Erreur du fournisseur IA Gemini (HTTP " + res.statusCode() + ")");
            JsonNode root = Json.MAPPER.readTree(res.body());
            if (!root.path("promptFeedback").path("blockReason").isMissingNode()) {
                throw new LlmException("Le modele a refuse la demande");
            }
            JsonNode cand = root.path("candidates").path(0);
            String finish = cand.path("finishReason").asText("");
            if ("MAX_TOKENS".equals(finish)) throw new LlmException("Reponse du modele tronquee");
            StringBuilder text = new StringBuilder();
            for (JsonNode part : cand.path("content").path("parts")) {
                if (!part.path("thought").asBoolean(false)) text.append(part.path("text").asText(""));
            }
            if (text.isEmpty()) throw new LlmException(finish.isEmpty() ? "Reponse du modele vide" : "Le modele a refuse la demande");
            JsonNode usage = root.path("usageMetadata");
            long out = usage.path("candidatesTokenCount").asLong(0) + usage.path("thoughtsTokenCount").asLong(0);
            return new ChatResult(text.toString(), "gemini:" + root.path("modelVersion").asText(model),
                    usage.path("promptTokenCount").asLong(0), out);
        } catch (LlmException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Generation interrompue", e);
        } catch (Exception e) {
            throw new LlmException("Fournisseur IA Gemini injoignable ou reponse invalide", e);
        }
    }
}
