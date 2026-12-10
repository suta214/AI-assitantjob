package com.jobagent.matching;

import com.jobagent.job.JobOffer;
import com.jobagent.profile.FactStatus;
import com.jobagent.profile.PreferenceData;
import com.jobagent.profile.ProfileData;
import com.jobagent.profile.WorkAuthStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VisaScoringTest {

    private static ProfileData residentOf(String country, List<ProfileData.WorkAuthorization> auths) {
        ProfileData e = ProfileData.empty();
        return new ProfileData(e.fullName(), e.headline(), e.email(), e.phone(), e.city(), country, e.summary(),
                e.skills(), e.languages(), e.experiences(), e.education(), e.experienceYears(), e.experienceStatus(),
                e.availability(), e.mobility(), auths, e.salaryExpectation(), e.updatedAt());
    }

    private static JobOffer offerIn(String country) {
        JobOffer job = new JobOffer(null, null, "test", "https://example.com/offre");
        job.setCountry(country);
        return job;
    }

    @Test
    void offre_dans_le_pays_de_residence_ne_demande_pas_de_visa() {
        var out = Scorer.visa(residentOf("MA", List.of()), PreferenceData.defaults(), offerIn("MA"));
        assertThat(out.criterion().status()).isEqualTo(Criterion.Status.MET);
        assertThat(out.criterion().coefficient()).isEqualTo(1.0);
        assertThat(out.criterion().detail()).contains("Maroc").contains("pas de visa");
        assertThat(out.unknowns()).isEmpty();
        assertThat(out.determinantUnknown()).isFalse();
    }

    @Test
    void offre_a_l_etranger_reste_a_verifier() {
        var out = Scorer.visa(residentOf("MA", List.of()), PreferenceData.defaults(), offerIn("DE"));
        assertThat(out.criterion().status()).isEqualTo(Criterion.Status.UNCERTAIN);
        assertThat(out.criterion().detail()).contains("Allemagne");
    }

    @Test
    void une_declaration_explicite_du_profil_reste_prioritaire() {
        var auths = List.of(new ProfileData.WorkAuthorization("MA", WorkAuthStatus.NOT_AUTHORIZED, null));
        var out = Scorer.visa(residentOf("MA", auths), PreferenceData.defaults(), offerIn("MA"));
        assertThat(out.criterion().status()).isNotEqualTo(Criterion.Status.MET);
    }
}
