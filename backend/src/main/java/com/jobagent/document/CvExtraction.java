package com.jobagent.document;

import java.util.List;

/** Proposition extraite d'un CV : rien n'est enregistre tant que la personne ne l'a pas validee. */
public record CvExtraction(String fullName, String headline, String linkedin, List<String> skills, List<Lang> languages,
                           List<String> emails, List<String> phones, List<Edu> education, List<Exp> experiences,
                           String textPreview) {
    public record Lang(String code, String name, String level) {}

    public record Edu(String degree, String school, String field, Integer year) {}

    /** Dates au format YYYY-MM ; endDate null = poste en cours ou fin non detectee. */
    public record Exp(String title, String company, String location, String startDate, String endDate, String description) {}
}
