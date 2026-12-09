package com.jobagent.ai;

/**
 * Entree de generation : faits confirmes du profil (JSON) et offre (donnee non fiable).
 * Aucun secret, jeton OAuth ou capacite d'envoi n'est transmis au modele.
 */
public record GenerationInput(String candidateFactsJson, String jobTitle, String company, String jobLocation,
                              String jobDescription, String targetLanguage) {}
