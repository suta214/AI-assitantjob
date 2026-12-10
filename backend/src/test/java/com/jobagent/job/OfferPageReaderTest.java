package com.jobagent.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobagent.common.ApiException;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OfferPageReaderTest {
    private final OfferPageReader reader = new OfferPageReader(new ObjectMapper());

    @Test
    void lit_les_donnees_structurees_jobposting() {
        String html = """
            <html><head><title>Offre</title>
            <script type="application/ld+json">
            {"@context":"https://schema.org","@graph":[{"@type":"WebPage"},{
              "@type":"JobPosting","title":"Software Engineer Intern",
              "hiringOrganization":{"@type":"Organization","name":"Entreprise Fictive"},
              "jobLocation":[{"@type":"Place","address":{"addressLocality":"Casablanca","addressCountry":"Maroc"}}],
              "employmentType":["INTERN"],
              "description":"&lt;p&gt;Stage &lt;b&gt;Java&lt;/b&gt; et Spring Boot.&lt;/p&gt;&lt;ul&gt;&lt;li&gt;Anglais B2&lt;/li&gt;&lt;/ul&gt;"
            }]}
            </script></head><body><p>texte</p></body></html>""";
        var p = reader.parse("https://exemple.test/offre/1", html);
        assertThat(p.method()).isEqualTo("JOB_POSTING");
        assertThat(p.title()).isEqualTo("Software Engineer Intern");
        assertThat(p.company()).isEqualTo("Entreprise Fictive");
        assertThat(p.location()).isEqualTo("Casablanca");
        assertThat(p.country()).isEqualTo("MA");
        assertThat(p.contractType()).isEqualTo(ContractType.INTERNSHIP);
        assertThat(p.description()).contains("Stage Java et Spring Boot.").contains("Anglais B2").doesNotContain("<");
    }

    @Test
    void repli_sur_le_texte_de_la_page() {
        String html = """
            <html><head><title>Ignore</title><meta property="og:title" content="Développeur Angular"/>
            <meta property="og:site_name" content="Carrieres Fictives"/></head>
            <body><nav>menu</nav><main><h1>Développeur Angular</h1><p>Missions : interfaces web.</p></main>
            <script>var x=1;</script></body></html>""";
        var p = reader.parse("https://exemple.test/o", html);
        assertThat(p.method()).isEqualTo("PAGE_TEXT");
        assertThat(p.title()).isEqualTo("Développeur Angular");
        assertThat(p.company()).isEqualTo("Carrieres Fictives");
        assertThat(p.description()).contains("Missions : interfaces web.").doesNotContain("menu").doesNotContain("var x");
        assertThat(p.country()).isNull();
        assertThat(p.warnings()).isNotEmpty();
    }

    @Test
    void codes_pays_depuis_nom_ou_code() {
        assertThat(OfferPageReader.countryCode("MA")).isEqualTo("MA");
        assertThat(OfferPageReader.countryCode("MAR")).isEqualTo("MA");
        assertThat(OfferPageReader.countryCode("Germany")).isEqualTo("DE");
        assertThat(OfferPageReader.countryCode("Allemagne")).isEqualTo("DE");
        assertThat(OfferPageReader.countryCode("Maroc")).isEqualTo("MA");
        assertThat(OfferPageReader.countryCode("Atlantide")).isNull();
    }

    @Test
    void refuse_les_sites_qui_interdisent_la_lecture_automatique() {
        assertThatThrownBy(() -> OfferPageReader.checkedUri("https://www.linkedin.com/jobs/view/123"))
                .isInstanceOf(ApiException.class).hasMessageContaining("LinkedIn");
        assertThatThrownBy(() -> OfferPageReader.checkedUri("https://ma.indeed.com/viewjob?jk=1"))
                .isInstanceOf(ApiException.class).hasMessageContaining("Indeed");
        assertThat(OfferPageReader.isForbiddenSite("www.rekrute.com")).isFalse();
    }

    @Test
    void refuse_les_liens_non_http_et_ports_inhabituels() {
        assertThatThrownBy(() -> OfferPageReader.checkedUri("file:///etc/passwd")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> OfferPageReader.checkedUri("http://exemple.test:8080/")).isInstanceOf(ApiException.class);
    }

    @Test
    void refuse_les_adresses_internes() throws Exception {
        for (String ip : new String[] {"127.0.0.1", "10.1.2.3", "192.168.1.1", "172.16.0.1", "169.254.169.254", "0.0.0.0",
                "100.64.0.1", "::1", "fd00::1", "::ffff:127.0.0.1"}) {
            assertThat(OfferPageReader.isPublic(InetAddress.getByName(ip))).as(ip).isFalse();
        }
        assertThat(OfferPageReader.isPublic(InetAddress.getByName("8.8.8.8"))).isTrue();
        assertThatThrownBy(() -> OfferPageReader.checkPublicHost("localhost")).isInstanceOf(ApiException.class);
    }
}
