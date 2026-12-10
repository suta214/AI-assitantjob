package com.jobagent.matching;

import com.jobagent.job.Availability;
import com.jobagent.job.JobOffer;
import com.jobagent.job.OpportunityFamily;
import com.jobagent.profile.PreferenceData;
import com.jobagent.profile.ProfileData;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** T19 date limite depassee, T20 statut a verifier : jamais presente comme ouverte sans preuve. */
class AvailabilityScoringTest {

    private static JobOffer offer(OpportunityFamily family) {
        JobOffer j = new JobOffer(null, null, "test", "https://example.com/programme");
        j.setTitle("Master Informatique (fictif)");
        j.setCountry("DE");
        j.setFamily(family);
        return j;
    }

    @Test
    void date_limite_depassee_bloque_l_opportunite() {
        JobOffer j = offer(OpportunityFamily.ACADEMIC);
        j.setAvailability(Availability.OPEN);
        j.setDeadlineAt(Instant.now().minus(Duration.ofDays(1)));
        var r = Scorer.score(ProfileData.empty(), PreferenceData.defaults(), j);
        assertThat(r.decision()).isEqualTo(Decision.BLOCKED);
        assertThat(r.blockers()).anyMatch(b -> b.contains("Date limite"));
    }

    @Test
    void candidatures_fermees_bloquent() {
        JobOffer j = offer(OpportunityFamily.SCHOLARSHIP);
        j.setAvailability(Availability.CLOSED);
        assertThat(Scorer.score(ProfileData.empty(), PreferenceData.defaults(), j).blockers())
                .anyMatch(b -> b.contains("fermees"));
    }

    @Test
    void statut_non_confirme_reste_a_verifier() {
        JobOffer j = offer(OpportunityFamily.ACADEMIC);
        j.setAvailability(Availability.TO_VERIFY);
        j.setDeadlineAt(Instant.now().plus(Duration.ofDays(30)));
        var r = Scorer.score(ProfileData.empty(), PreferenceData.defaults(), j);
        assertThat(r.blockers()).isEmpty();
        assertThat(r.unknowns()).anyMatch(u -> u.contains("a verifier"));
    }
}
