package com.jobagent.assistant;

import com.jobagent.job.OpportunityFamily;
import com.jobagent.profile.ProfileData;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Mode guide de l'assistant (sans IA) : comprehension des demandes de campagne et liens surs. */
class AssistantGuidedTest {
    private final AssistantService.Context vide = new AssistantService.Context(ProfileData.empty(), List.of(), List.of(), Map.of(),
            List.of(), List.of());

    @Test
    void comprend_une_campagne_de_masters_dans_deux_pays() {
        var d = AssistantService.guessDraft("Crée une campagne master en Allemagne et en Italie", vide);
        assertThat(d.family()).isEqualTo(OpportunityFamily.ACADEMIC);
        assertThat(d.countries()).containsExactlyInAnyOrder("DE", "IT");
        assertThat(d.titles()).contains("Master");
    }

    @Test
    void comprend_bourses_et_emploi_au_maroc() {
        assertThat(AssistantService.guessDraft("trouve moi des bourses au Canada", vide).family()).isEqualTo(OpportunityFamily.SCHOLARSHIP);
        var job = AssistantService.guessDraft("lance une recherche d'emploi de développeur java au Maroc", vide);
        assertThat(job.family()).isEqualTo(OpportunityFamily.JOB);
        assertThat(job.countries()).containsExactly("MA");
    }

    @Test
    void codes_pays_invalides_ignores_et_liens_limites_a_l_application() {
        var d = AssistantService.cleanDraft("", "JOB", List.of("de", "XX", "Australia"), List.of(), List.of(), vide);
        assertThat(d.countries()).containsExactly("DE");
        assertThat(AssistantService.SAFE_PATH.matcher("/jobs").matches()).isTrue();
        assertThat(AssistantService.SAFE_PATH.matcher("https://evil.example.com").matches()).isFalse();
        assertThat(AssistantService.SAFE_PATH.matcher("//evil.example.com").matches()).isFalse();
    }
}
