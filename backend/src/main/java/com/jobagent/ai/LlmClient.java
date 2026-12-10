package com.jobagent.ai;

/** Adaptateur interchangeable de generation (Claude, Ollama ou modele hors ligne). */
public interface LlmClient {
    String provider();

    String model();

    boolean configured();

    LlmResult generate(GenerationInput input);

    /** Conversation (assistant) avec sortie JSON contrainte. Non supportee par defaut : la passerelle bascule alors en mode guide. */
    default ChatResult chat(String system, java.util.List<ChatTurn> turns, java.util.Map<String, Object> jsonSchema) {
        throw new LlmException("Conversation non disponible avec " + provider());
    }
}
