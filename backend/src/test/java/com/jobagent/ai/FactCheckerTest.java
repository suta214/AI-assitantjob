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

    @Test
    void citerLeTitreDeLOffreNEstPasUneAffirmation() {
        var cite = FactChecker.check("Je postule au poste de Developpeur Java.", null, null, null, List.of(), vide, "MA", "Developpeur Java");
        assertThat(cite.violations()).isEmpty();
        var affirme = FactChecker.check("Je maitrise Java. Poste : Developpeur Java", null, null, null, List.of(), vide, "MA", "Developpeur Java");
        assertThat(affirme.violations()).anyMatch(v -> v.contains("Java"));
    }

    @Test
    void leTitreDuProfilEstUnFaitValide() {
        ProfileData e = ProfileData.empty();
        ProfileData p = new ProfileData(e.fullName(), "Developpeuse Full Stack Java / Angular", e.email(), e.phone(), e.city(), e.country(),
                e.summary(), e.skills(), e.languages(), e.experiences(), e.education(), e.experienceYears(), e.experienceStatus(),
                e.availability(), e.mobility(), e.workAuthorizations(), e.salaryExpectation(), e.updatedAt());
        var r = FactChecker.check("En tant que Developpeuse Full Stack Java / Angular, je postule.", null, null, null, List.of(), p, "MA");
        assertThat(r.violations()).isEmpty();
    }
}
