package com.jobagent.ai;

/** Reponse brute (JSON conforme au schema demande) d'un fournisseur pour l'assistant conversationnel. */
public record ChatResult(String json, String modelVersion, long inputTokens, long outputTokens) {}
