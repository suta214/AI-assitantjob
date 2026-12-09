package com.jobagent.document;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** CV entierement fictif. */
class CvParserTest {
    private static final String CV = """
            SARA EXEMPLE
            Développeuse Full Stack Java / Angular
            sara.exemple@example.com | +212 600 000 000 | linkedin.com/in/sara-exemple
            Casablanca

            EXPÉRIENCES PROFESSIONNELLES
            Développeuse Java - Société Fictive SA
            Mars 2022 - Présent
            • Développement d'API REST avec Spring Boot
            • Migration vers Angular

            Stagiaire développement web chez Agence Imaginaire
            02/2021 – 08/2021
            Création d'un site vitrine

            FORMATION
            Master en Génie Logiciel - Université Fictive de Rabat
            2021
            Licence en Informatique
            Faculté des Sciences Imaginaires, 2019

            COMPÉTENCES
            Java, Spring Boot, Angular, PostgreSQL

            LANGUES
            Français : courant (C1), Anglais : B2, Arabe : langue maternelle
            """;

    @Test
    void extraitIdentite() {
        var p = CvParser.parse(CV);
        assertThat(p.fullName()).isEqualTo("Sara Exemple");
        assertThat(p.headline()).isEqualTo("Développeuse Full Stack Java / Angular");
        assertThat(p.linkedin()).isEqualTo("linkedin.com/in/sara-exemple");
    }

    @Test
    void extraitExperiences() {
        var exps = CvParser.parse(CV).experiences();
        assertThat(exps).hasSize(2);
        assertThat(exps.get(0).title()).isEqualTo("Développeuse Java");
        assertThat(exps.get(0).company()).isEqualTo("Société Fictive SA");
        assertThat(exps.get(0).startDate()).isEqualTo("2022-03");
        assertThat(exps.get(0).endDate()).isNull();
        assertThat(exps.get(0).description()).contains("Spring Boot");
        assertThat(exps.get(1).title()).isEqualTo("Stagiaire développement web");
        assertThat(exps.get(1).company()).isEqualTo("Agence Imaginaire");
        assertThat(exps.get(1).startDate()).isEqualTo("2021-02");
        assertThat(exps.get(1).endDate()).isEqualTo("2021-08");
    }

    @Test
    void extraitFormations() {
        var edu = CvParser.parse(CV).education();
        assertThat(edu).hasSize(2);
        assertThat(edu.get(0).degree()).isEqualTo("Master");
        assertThat(edu.get(0).field()).isEqualTo("Génie Logiciel");
        assertThat(edu.get(0).school()).isEqualTo("Université Fictive de Rabat");
        assertThat(edu.get(0).year()).isEqualTo(2021);
        assertThat(edu.get(1).degree()).isEqualTo("Licence");
        assertThat(edu.get(1).field()).isEqualTo("Informatique");
        assertThat(edu.get(1).school()).isEqualTo("Faculté des Sciences Imaginaires");
        assertThat(edu.get(1).year()).isEqualTo(2019);
    }

    @Test
    void cvEnAnglais() {
        var p = CvParser.parse("""
                John Sample
                Software Engineer
                WORK EXPERIENCE
                Software Engineer at Acme Fictional Ltd
                Jan 2020 - Dec 2021
                Built microservices.
                EDUCATION
                BSc in Computer Science, Fictional University, 2019
                """);
        assertThat(p.fullName()).isEqualTo("John Sample");
        assertThat(p.experiences()).hasSize(1);
        assertThat(p.experiences().get(0).company()).isEqualTo("Acme Fictional Ltd");
        assertThat(p.experiences().get(0).startDate()).isEqualTo("2020-01");
        assertThat(p.experiences().get(0).endDate()).isEqualTo("2021-12");
        assertThat(p.education()).hasSize(1);
        assertThat(p.education().get(0).degree()).isEqualTo("BSc");
        assertThat(p.education().get(0).field()).isEqualTo("Computer Science");
        assertThat(p.education().get(0).school()).isEqualTo("Fictional University");
        assertThat(p.education().get(0).year()).isEqualTo(2019);
    }

    @Test
    void cvVideSansErreur() {
        var p = CvParser.parse("");
        assertThat(p.fullName()).isNull();
        assertThat(p.experiences()).isEmpty();
        assertThat(p.education()).isEmpty();
    }
}
