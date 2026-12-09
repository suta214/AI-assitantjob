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

/** Generation via un serveur Ollama (modele local ou serveur dedie), sortie contrainte par schema JSON. */
public class OllamaLlmClient implements LlmClient {
    private static final Map<String, Object> STRING = Map.of("type", "string");
    private static final Map<String, Object> STRINGS = Map.of("type", "array", "items", STRING);
    private static final Map<String, Object> SCHEMA = Map.of(
            "type", "object",
            "required", List.of("language", "coverLetter", "emailSubject", "emailBody", "cvVariant", "answers",
                    "factsUsed", "warnings", "unknowns"),
            "properties", Map.of(
                    "language", STRING, "coverLetter", STRING, "emailSubject", STRING, "emailBody", STRING,
                    "cvVariant", STRING, "factsUsed", STRINGS, "warnings", STRINGS, "unknowns", STRINGS,
                    "answers", Map.of("type", "array", "items", Map.of("type", "object",
                            "required", List.of("question", "answer", "category"),
                            "properties", Map.of("question", STRING, "answer", STRING, "category", STRING)))));

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String baseUrl;
    private final String model;

    public OllamaLlmClient(AppProperties props) {
        this.baseUrl = props.ai().ollamaUrl().replaceAll("/+$", "");
        this.model = props.ai().ollamaModel();
    }

    @Override public String provider() { return "ollama"; }

    @Override public String model() { return model; }

    @Override public boolean configured() { return true; }

    @Override
    public LlmResult generate(GenerationInput input) {
        Map<String, Object> body = Map.of(
                "model", model,
                "stream", false,
                "format", SCHEMA,
                "options", Map.of("temperature", 0.3),
                "messages", List.of(Map.of("role", "system", "content", Prompts.SYSTEM),
                        Map.of("role", "user", "content", Prompts.user(input))));
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/api/chat"))
                    .timeout(Duration.ofMinutes(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(Json.write(body))).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 400) throw new LlmException("Erreur Ollama (HTTP " + res.statusCode() + ")");
            JsonNode root = Json.MAPPER.readTree(res.body());
            GeneratedDraft draft = Json.MAPPER.readValue(root.path("message").path("content").asText(), GeneratedDraft.class);
            return new LlmResult(draft, "ollama:" + model, root.path("prompt_eval_count").asLong(0), root.path("eval_count").asLong(0));
        } catch (LlmException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Generation interrompue", e);
        } catch (Exception e) {
            throw new LlmException("Serveur Ollama injoignable ou reponse invalide", e);
        }
    }
}
