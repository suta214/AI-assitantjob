package com.jobagent.matching;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class LanguagesTest {
    private static Map<String, String> levels(String text) {
        return Languages.mentions(text).stream()
                .collect(Collectors.toMap(Languages.Mention::code, m -> String.valueOf(m.level())));
    }

    @Test
    void chaqueLangueGardeSonPropreNiveauSurUneLigne() {
        var l = levels("Français courant, Anglais B2, Allemand A2, Amazighe langue maternelle");
        assertThat(l).containsEntry("fr", "C1").containsEntry("en", "B2").containsEntry("de", "A2").containsEntry("zgh", "C2");
    }

    @Test
    void niveauEntreParentheses() {
        var l = levels("Langues : Français (C2) | Anglais (C1) | Espagnol (notions)");
        assertThat(l).containsEntry("fr", "C2").containsEntry("en", "C1").containsEntry("es", "A2");
    }

    @Test
    void niveauSurLaLigneSuivante() {
        var l = levels("Anglais\nB2\nArabe\nlangue maternelle");
        assertThat(l).containsEntry("en", "B2").containsEntry("ar", "C2");
    }

    @Test
    void sansNiveau() {
        assertThat(levels("Anglais, Italien")).containsEntry("en", "null").containsEntry("it", "null");
    }
}
