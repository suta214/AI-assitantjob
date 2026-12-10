package com.jobagent.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Textes fictifs de CV : la langue sert a choisir le CV dans la langue de l'offre. */
class TextLanguageTest {

    @Test
    void reconnait_les_langues_des_cv() {
        assertThat(TextLanguage.detect("Développeuse Java avec 3 ans d'expérience dans le développement des applications web "
                + "et la conception des API pour les équipes du projet.")).isEqualTo("fr");
        assertThat(TextLanguage.detect("Java developer with 3 years of experience in the design of web applications "
                + "and the development of APIs for our teams.")).isEqualTo("en");
        assertThat(TextLanguage.detect("Ich bin Entwicklerin mit Erfahrung in der Entwicklung und die Gestaltung "
                + "von Anwendungen, mit Java und Spring für das Team.")).isEqualTo("de");
        assertThat(TextLanguage.detect("مطورة برمجيات لديها خبرة في تطوير تطبيقات الويب")).isEqualTo("ar");
    }

    @Test
    void ne_conclut_pas_sans_indice() {
        assertThat(TextLanguage.detect("Java Spring Angular Docker")).isNull();
        assertThat(TextLanguage.detect("")).isNull();
    }
}
