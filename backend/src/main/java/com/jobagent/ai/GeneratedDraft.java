package com.jobagent.ai;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.List;

/** Sortie structuree attendue du LLM (validee par schema, puis controlee par le backend). */
public record GeneratedDraft(
        @JsonPropertyDescription("Language code of the generated texts: fr, en or de")
        String language,
        @JsonPropertyDescription("Complete cover letter, plain text, no placeholders except the exact marker for missing facts")
        String coverLetter,
        @JsonPropertyDescription("Email subject line for the application")
        String emailSubject,
        @JsonPropertyDescription("Short email body that accompanies the attached CV and cover letter")
        String emailBody,
        @JsonPropertyDescription("Tailored CV highlights: a short profile summary and bullet points reordering ONLY the candidate's confirmed facts")
        String cvVariant,
        @JsonPropertyDescription("Answers to explicit questions asked in the job offer, if any")
        List<DraftAnswer> answers,
        @JsonPropertyDescription("Each candidate fact actually used in the texts, quoted briefly")
        List<String> factsUsed,
        @JsonPropertyDescription("Warnings for the candidate (e.g. requirement she may not meet)")
        List<String> warnings,
        @JsonPropertyDescription("Information requested by the offer that is missing from the candidate facts")
        List<String> unknowns) {

    public record DraftAnswer(
            @JsonPropertyDescription("Question as asked in the offer") String question,
            @JsonPropertyDescription("Answer based only on confirmed facts, or exactly the missing-fact marker") String answer,
            @JsonPropertyDescription("One of VISA, SALARY, AVAILABILITY, CONSENT when the question is about it, otherwise NONE") String category) {}
}
