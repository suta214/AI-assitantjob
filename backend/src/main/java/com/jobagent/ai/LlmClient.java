package com.jobagent.ai;

/** Adaptateur interchangeable de generation (Claude, Ollama ou modele hors ligne). */
public interface LlmClient {
    String provider();

    String model();

    boolean configured();

    LlmResult generate(GenerationInput input);
}
