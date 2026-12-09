package com.jobagent.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.jobagent.common.Json;
import com.jobagent.matching.SkillVocabulary;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Generation hors ligne, sans IA, a partir de modeles : utile en developpement, en test, ou sans fournisseur IA.
 * N'utilise que les faits confirmes fournis (meme garantie que le LLM).
 */
public class TemplateLlmClient implements LlmClient {
    @Override public String provider() { return "template"; }

    @Override public String model() { return "template-v1"; }

    @Override public boolean configured() { return true; }

    @Override
    public LlmResult generate(GenerationInput in) {
        JsonNode f;
        try {
            f = Json.MAPPER.readTree(in.candidateFactsJson());
        } catch (Exception e) {
            throw new LlmException("Faits du profil illisibles", e);
        }
        String name = f.path("fullName").asText("");
        String headline = f.path("headline").asText("");
        Set<String> offerSkills = SkillVocabulary.find(in.jobTitle() + " " + in.jobDescription());
        List<String> mySkills = new ArrayList<>();
        f.path("skills").forEach(s -> mySkills.add(s.path("name").asText()));
        Set<String> common = new LinkedHashSet<>();
        for (String s : mySkills) if (offerSkills.contains(SkillVocabulary.canonical(s))) common.add(s);
        List<String> highlight = new ArrayList<>(common.isEmpty() ? mySkills.subList(0, Math.min(3, mySkills.size())) : common);
        if (highlight.size() > 4) highlight = highlight.subList(0, 4);
        String skills = String.join(", ", highlight);
        String company = in.company() == null || in.company().isBlank() ? null : in.company();
        String lang = in.targetLanguage();

        String letter, subject, body;
        switch (lang) {
            case "en" -> {
                letter = "Dear Hiring Team,\n\nI am writing to apply for the position of " + in.jobTitle()
                        + (company == null ? "" : " at " + company) + ". "
                        + (headline.isBlank() ? "" : "As a " + headline + ", ")
                        + "I would welcome the opportunity to contribute to your team."
                        + (skills.isBlank() ? "" : "\n\nMy experience includes " + skills + ", which match the needs described in your offer.")
                        + "\n\nI would be glad to discuss my application with you. Please find my CV attached.\n\nKind regards,\n" + name;
                subject = "Application - " + in.jobTitle();
                body = "Dear Hiring Team,\n\nPlease find attached my CV and cover letter for the position of " + in.jobTitle()
                        + ". I remain available for any further information.\n\nKind regards,\n" + name;
            }
            case "de" -> {
                letter = "Sehr geehrte Damen und Herren,\n\nhiermit bewerbe ich mich um die Stelle als " + in.jobTitle()
                        + (company == null ? "" : " bei " + company) + ". "
                        + (headline.isBlank() ? "" : "Als " + headline + " ")
                        + "möchte ich gerne zu Ihrem Team beitragen."
                        + (skills.isBlank() ? "" : "\n\nZu meinen Kenntnissen gehören " + skills + ", die den Anforderungen Ihrer Ausschreibung entsprechen.")
                        + "\n\nÜber eine Einladung zu einem Gespräch freue ich mich. Meinen Lebenslauf finden Sie im Anhang.\n\nMit freundlichen Grüßen\n" + name;
                subject = "Bewerbung - " + in.jobTitle();
                body = "Sehr geehrte Damen und Herren,\n\nanbei sende ich Ihnen meinen Lebenslauf und mein Anschreiben für die Stelle als "
                        + in.jobTitle() + ". Für Rückfragen stehe ich gerne zur Verfügung.\n\nMit freundlichen Grüßen\n" + name;
            }
            default -> {
                letter = "Madame, Monsieur,\n\nJe vous adresse ma candidature au poste de " + in.jobTitle()
                        + (company == null ? "" : " au sein de " + company) + ". "
                        + (headline.isBlank() ? "" : "En tant que " + headline + ", ")
                        + "je souhaite mettre mes compétences au service de votre équipe."
                        + (skills.isBlank() ? "" : "\n\nJ'ai notamment travaillé avec " + skills + ", en lien avec les besoins décrits dans votre offre.")
                        + "\n\nJe reste à votre disposition pour échanger sur ma candidature. Vous trouverez mon CV en pièce jointe.\n\n"
                        + "Je vous prie d'agréer, Madame, Monsieur, mes salutations distinguées.\n\n" + name;
                subject = "Candidature - " + in.jobTitle();
                body = "Madame, Monsieur,\n\nVeuillez trouver ci-joints mon CV et ma lettre de motivation pour le poste de "
                        + in.jobTitle() + ". Je reste à votre disposition pour tout complément d'information.\n\nCordialement,\n" + name;
            }
        }
        StringBuilder cv = new StringBuilder(headline.isBlank() ? "" : headline + "\n");
        for (String s : highlight) cv.append("- ").append(s).append('\n');
        f.path("experiences").forEach(e -> cv.append("- ").append(e.path("title").asText()).append(" - ")
                .append(e.path("company").asText()).append('\n'));
        List<String> used = new ArrayList<>(highlight);
        if (!headline.isBlank()) used.add(headline);
        return new LlmResult(new GeneratedDraft(lang, letter, subject, body, cv.toString().trim(), List.of(), used,
                List.of("Brouillon genere sans IA a partir d'un modele : personnalisez-le avant approbation."), List.of()),
                model(), 0, 0);
    }
}
