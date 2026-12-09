package com.jobagent.job;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OfferAnalyzerTest {
    @Test
    void detecteLeRefusDeSponsoring() {
        assertThat(OfferAnalyzer.visaStatus("Unfortunately we cannot sponsor visas for this role."))
                .isEqualTo(VisaStatus.REFUSED);
    }

    @Test
    void detecteLeSponsoringConfirme() {
        assertThat(OfferAnalyzer.visaStatus("Visa sponsorship available for the right candidate."))
                .isEqualTo(VisaStatus.CONFIRMED);
    }

    @Test
    void neConclutRienSansMention() {
        assertThat(OfferAnalyzer.visaStatus("Java developer, Spring Boot.")).isEqualTo(VisaStatus.UNKNOWN);
    }
}
