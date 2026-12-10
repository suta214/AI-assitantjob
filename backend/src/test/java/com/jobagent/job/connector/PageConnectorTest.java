package com.jobagent.job.connector;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobagent.job.OfferPageReader;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Donnees fictives : verifie que rien de ce que l'IA renverrait sans appui dans la page n'est conserve. */
class PageConnectorTest {

    private static final String PAGE_URL = "https://universite-fictive.example/masters";
    private static final OfferPageReader.PageContent PAGE = new OfferPageReader.PageContent(PAGE_URL, """
            Masters internationaux 2027
            Master en Génie Logiciel <https://universite-fictive.example/masters/genie-logiciel>
            Candidatures ouvertes jusqu'au 15 mars 2027. Enseignement en anglais.
            Master Data Science <https://universite-fictive.example/masters/data>
            Les candidatures sont closes pour cette année.
            Bourse d'excellence Fictive : date limite le 1er avril 2027.
            """, Set.of("https://universite-fictive.example/masters/genie-logiciel",
            "https://universite-fictive.example/masters/data"));

    @Test
    void ne_garde_que_ce_qui_est_ecrit_dans_la_page() throws Exception {
        String ai = """
                {"opportunities": [
                  {"title": "Master en genie logiciel", "url": "https://universite-fictive.example/masters/genie-logiciel",
                   "organization": "Université Fictive", "city": "Rabat", "country": "Maroc", "status": "OPEN",
                   "deadline": "2027-03-15", "deadlineQuote": "Candidatures ouvertes jusqu'au 15 mars 2027",
                   "summary": "Enseignement en anglais."},
                  {"title": "Master Data Science", "url": "https://universite-fictive.example/masters/data", "status": "CLOSED"},
                  {"title": "Bourse d'excellence Fictive", "url": "https://site-invente.example/bourse", "status": "TO_VERIFY",
                   "deadline": "2027-04-01", "deadlineQuote": "date limite le 30 avril 2027"},
                  {"title": "Doctorat en robotique spatiale", "url": "", "status": "OPEN"}
                ]}""";
        List<RawJob> out = PageConnector.toRawJobs(new ObjectMapper().readTree(ai), PAGE, 10);

        assertThat(out).extracting(RawJob::title)
                .containsExactly("Master en genie logiciel", "Bourse d'excellence Fictive");   // ferme et invente exclus

        RawJob master = out.get(0);
        assertThat(master.url()).isEqualTo("https://universite-fictive.example/masters/genie-logiciel");
        assertThat(master.expiresAt()).isEqualTo(Instant.parse("2027-03-15T23:59:00Z"));
        assertThat(master.location()).isEqualTo("Rabat, Maroc");
        assertThat(master.descriptionHtml()).contains("Enseignement en anglais.", "à vérifier");

        RawJob bourse = out.get(1);
        assertThat(bourse.url()).isEqualTo(PAGE_URL);          // lien absent de la page : renvoi vers la page source
        assertThat(bourse.expiresAt()).isNull();               // citation de date absente de la page : pas de date limite
        assertThat(bourse.externalId()).startsWith(PAGE_URL + "#");
    }

    @Test
    void respecte_le_nombre_maximum() throws Exception {
        String ai = """
                {"opportunities": [
                  {"title": "Master en Génie Logiciel", "url": "", "status": "OPEN"},
                  {"title": "Bourse d'excellence Fictive", "url": "", "status": "OPEN"}
                ]}""";
        assertThat(PageConnector.toRawJobs(new ObjectMapper().readTree(ai), PAGE, 1)).hasSize(1);
    }
}
