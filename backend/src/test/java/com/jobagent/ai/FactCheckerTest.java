package com.jobagent.ai;

import com.jobagent.profile.ProfileData;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Le controle anti-invention doit signaler tout fait absent du profil confirme. */
class FactCheckerTest {
    private final ProfileData vide = ProfileData.empty();

    @Test
    void signaleUnDiplomeInvente() {
        var r = FactChecker.check("Titulaire d'un Master en informatique.", null, null, null, List.of(), vide, "DE");
        assertThat(r.violations()).anyMatch(v -> v.contains("master"));
    }

    @Test
    void signaleUneDeclarationDeDroitAuTravailNonConfirmee() {
        var r = FactChecker.check("I am authorized to work in Germany.", null, null, null, List.of(), vide, "DE");
        assertThat(r.violations()).anyMatch(v -> v.contains("droit au travail"));
    }

    @Test
    void signaleUneDureeDExperienceNonConfirmee() {
        var r = FactChecker.check("J'ai 5 ans d'experience en developpement.", null, null, null, List.of(), vide, null);
        assertThat(r.violations()).anyMatch(v -> v.contains("5 ans"));
    }

    @Test
    void signaleLesMarqueursACompleter() {
        var r = FactChecker.check("Disponible le " + Prompts.MISSING, null, null, null, List.of(), vide, null);
        assertThat(r.violations()).isNotEmpty();
    }
}
