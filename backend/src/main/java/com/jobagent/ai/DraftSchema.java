package com.jobagent.ai;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Schema JSON de {@link GeneratedDraft}, partage par les fournisseurs a sortie contrainte (Ollama, Gemini, OpenAI).
 * La variante stricte (objets fermes, tous les champs requis) est exigee par le mode « strict » d'OpenAI.
 */
public final class DraftSchema {
    private static final List<String> FIELDS = List.of("language", "coverLetter", "emailSubject", "emailBody", "cvVariant",
            "answers", "factsUsed", "warnings", "unknowns");

    private DraftSchema() {}

    public static Map<String, Object> schema(boolean strict) {
        Map<String, Object> string = Map.of("type", "string");
        Map<String, Object> strings = Map.of("type", "array", "items", string);
        Map<String, Object> answer = object(strict, List.of("question", "answer", "category"),
                Map.of("question", string, "answer", string, "category", string));
        Map<String, Object> props = new LinkedHashMap<>();
        for (String f : List.of("language", "coverLetter", "emailSubject", "emailBody", "cvVariant")) props.put(f, string);
        props.put("answers", Map.of("type", "array", "items", answer));
        for (String f : List.of("factsUsed", "warnings", "unknowns")) props.put(f, strings);
        return object(strict, FIELDS, props);
    }

    private static Map<String, Object> object(boolean strict, List<String> required, Map<String, Object> props) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("type", "object");
        o.put("properties", props);
        o.put("required", required);
        if (strict) o.put("additionalProperties", false);
        return o;
    }
}
