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

    @Test
    void type_de_contrat_formation_lu_dans_l_intitule_seulement() {
        // Exigence de diplome dans la description : ce n'est pas une Ausbildung.
        assertThat(OfferAnalyzer.contractType("Junior SAP Consultant (m/w/d) | Vollzeit",
                "Studium/Ausbildung im Bereich Informatik. Festanstellung.", null)).isEqualTo(ContractType.CDI);
        assertThat(OfferAnalyzer.contractType("Ausbildung Fachinformatiker", "", null)).isEqualTo(ContractType.AUSBILDUNG);
        assertThat(OfferAnalyzer.contractType("Software Engineer Intern", "", null)).isEqualTo(ContractType.INTERNSHIP);
        assertThat(OfferAnalyzer.contractType("Developpeur Java", "A ce stage du projet, vous rejoindrez l'equipe.", null)).isNull();
        assertThat(OfferAnalyzer.contractType("Developpeur Java", "Contrat : CDD de 12 mois", null)).isEqualTo(ContractType.CDD);
        assertThat(OfferAnalyzer.contractType("Data Analyst", "Unbefristete Stelle", null)).isNull();
    }
}
