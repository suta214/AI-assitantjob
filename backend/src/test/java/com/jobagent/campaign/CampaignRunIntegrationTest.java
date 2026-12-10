package com.jobagent.campaign;

import com.jobagent.job.CollectionService;
import com.jobagent.job.CollectionService.CollectResult;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Recherche reelle d'une campagne (collecte simulee : aucun appel aux sites d'emploi pendant les tests). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CampaignRunIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired CampaignOrchestrator orchestrator;
    @MockitoBean CollectionService collection;

    private Cookie csrf;

    private static Cookie cookie(MockHttpServletResponse r, String name) {
        return Arrays.stream(r.getCookies()).filter(c -> c.getName().equals(name) && c.getMaxAge() != 0).findFirst().orElse(null);
    }

    private Cookie register(String email) throws Exception {
        csrf = cookie(mvc.perform(get("/api/auth/csrf")).andReturn().getResponse(), "XSRF-TOKEN");
        var r = mvc.perform(post("/api/auth/register").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"Fictif-Test-123!\",\"fullName\":\"Test\"}"))
                .andReturn().getResponse();
        return cookie(r, "JA_SESSION");
    }

    private MockHttpServletResponse call(MockHttpServletRequestBuilder b, Cookie session, String body) throws Exception {
        b = b.cookie(csrf, session).header("X-XSRF-TOKEN", csrf.getValue());
        if (body != null) b = b.contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(b).andReturn().getResponse();
    }

    private UUID job(String title, String country, String desc) {
        UUID source = jdbc.queryForObject("SELECT id FROM app.sources WHERE name = 'Arbeitnow'", UUID.class);
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO app.job_offers (id, source_id, external_id, canonical_url, title, company, location, country,
                  remote_type, contract_type, description, visa_status, expired, collected_at, family, category, availability, last_verified_at)
                VALUES (?, ?, ?, ?, ?, 'Société Fictive', 'Ville', ?, 'ONSITE', 'CDI', ?, 'UNKNOWN', FALSE, ?, 'JOB', 'CDI', 'OPEN', ?)""",
                id, source, "test-" + id, "https://example.com/offre/" + id, title, country, desc,
                Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
        return id;
    }

    private String waitExecution(UUID campaign, int expectedCount) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT status, found_count, new_count, summary FROM app.campaign_executions WHERE campaign_id = ? ORDER BY started_at", campaign);
            if (rows.size() >= expectedCount) {
                var last = rows.get(expectedCount - 1);
                String st = (String) last.get("status");
                if (!st.equals("PENDING") && !st.equals("RUNNING")) return st + "|" + last.get("found_count") + "|" + last.get("new_count") + "|" + last.get("summary");
            }
            Thread.sleep(100);
        }
        return "TIMEOUT";
    }

    @Test
    void recherche_manuelle_planifiee_et_arret_d_urgence() throws Exception {
        UUID ok = job("Java Entwickler (m/w/d)", "DE", "Spring Boot, REST, PostgreSQL");
        UUID horsZone = job("Java Developer", "FR", "Spring Boot");
        UUID sansRapport = job("Koch (m/w/d)", "DE", "Küche und Restaurant");
        when(collection.collect(any(), any())).thenReturn(new CollectResult(List.of(ok, horsZone, sansRapport), 3, 3, 0, List.of()));

        var s = register("run-test@example.com");
        String body = """
                {"name":"Java en Allemagne","family":"JOB","criteria":{"geo":{"countries":["DE"]},"titles":["Java"]},
                 "schedule":{"frequency":"DAILY","times":["09:00"],"timezone":"UTC"},"minScore":0}""";
        var created = call(post("/api/campaigns"), s, body);
        UUID campaign = UUID.fromString(created.getContentAsString().replaceAll("(?s).*?\"id\":\"([0-9a-f-]{36})\".*", "$1"));

        // 1. Recherche manuelle
        var run = call(post("/api/campaigns/" + campaign + "/run"), s, null);
        assertThat(run.getStatus()).isEqualTo(202);
        String first = waitExecution(campaign, 1);
        assertThat(first).startsWith("SUCCEEDED|1|1|").contains("3 offre(s) examinée(s)").contains("hors zone (1)")
                .contains("sans rapport");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM app.campaign_opportunities WHERE campaign_id = ?", Integer.class, campaign)).isEqualTo(1);
        UUID userId = jdbc.queryForObject("SELECT id FROM app.users WHERE email = 'run-test@example.com'", UUID.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM app.matches WHERE user_id = ? AND job_id = ?", Integer.class, userId, ok)).isEqualTo(1);
        // Mode assiste (defaut) : une notification « offres compatibles » + une « dossier a valider »
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM app.notifications WHERE user_id = ?", Integer.class, userId)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM app.applications WHERE user_id = ? AND job_id = ?", Integer.class, userId, ok)).isEqualTo(1);
        assertThat(call(get("/api/campaigns/" + campaign + "/executions"), s, null).getContentAsString()).contains("\"trigger\":\"MANUAL\"");

        // 2. Recherche planifiee via le point d'entree n8n : jeton obligatoire, campagne reservee une seule fois
        call(post("/api/campaigns/" + campaign + "/activate"), s, null);
        jdbc.update("UPDATE app.campaigns SET next_run_at = ? WHERE id = ?", Timestamp.from(Instant.now().minusSeconds(60)), campaign);
        assertThat(mvc.perform(post("/internal/orchestrator/tick")).andReturn().getResponse().getStatus()).isIn(401, 403);
        var tick = mvc.perform(post("/internal/orchestrator/tick").header("X-Internal-Token", "jeton-interne-de-test-fictif-0123")).andReturn().getResponse();
        assertThat(tick.getStatus()).isEqualTo(200);
        assertThat(tick.getContentAsString()).contains("\"started\":1");
        assertThat(orchestrator.tick().started()).isZero();
        String second = waitExecution(campaign, 2);
        assertThat(second).startsWith("SUCCEEDED|1|0|");  // deja rattachee : rien de nouveau
        Timestamp next = jdbc.queryForObject("SELECT next_run_at FROM app.campaigns WHERE id = ?", Timestamp.class, campaign);
        assertThat(next.toInstant()).isAfter(Instant.now());
        verify(collection, times(1)).collect(any(), any());  // resultat reutilise (cache 30 min)

        // 3. Arret d'urgence
        var stop = call(post("/api/campaigns/emergency-stop"), s, null);
        assertThat(stop.getContentAsString()).contains("\"paused\":1");
        assertThat(jdbc.queryForObject("SELECT status FROM app.campaigns WHERE id = ?", String.class, campaign)).isEqualTo("PAUSED");
        jdbc.update("UPDATE app.campaigns SET next_run_at = ? WHERE id = ?", Timestamp.from(Instant.now().minusSeconds(60)), campaign);
        assertThat(orchestrator.tick().started()).isZero();
    }
}
