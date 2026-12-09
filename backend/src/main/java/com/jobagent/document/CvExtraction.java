package com.jobagent.document;

import java.util.List;

/** Proposition extraite d'un CV : rien n'est enregistre tant que la candidate ne l'a pas validee. */
public record CvExtraction(List<String> skills, List<Lang> languages, List<String> emails, List<String> phones,
                           String textPreview) {
    public record Lang(String code, String name, String level) {}
}
