package com.jobagent.campaign;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Campagnes : cycle de vie complet et isolation entre deux comptes fictifs (environnement de test H2). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CampaignIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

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
        assertThat(r.getStatus()).isEqualTo(201);
        return cookie(r, "JA_SESSION");
    }

    private MockHttpServletResponse call(MockHttpServletRequestBuilder b, Cookie session, String body) throws Exception {
        b = b.cookie(csrf, session).header("X-XSRF-TOKEN", csrf.getValue());
        if (body != null) b = b.contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(b).andReturn().getResponse();
    }

    private static String id(MockHttpServletResponse r) throws Exception {
        return r.getContentAsString().replaceAll("(?s).*?\"id\":\"([0-9a-f-]{36})\".*", "$1");
    }

    private static final String MAROC_UNE_SEMAINE = """
            {"name":"Informatique au Maroc","family":"JOB",
             "criteria":{"geo":{"countries":["ma"]},"categories":["CDI","INTERNSHIP"],"titles":["Développeur Java"]},
             "schedule":{"frequency":"DAILY","times":["09:00","18:00"],"timezone":"Africa/Casablanca"},
             "endsOn":"2099-12-31"}""";

    @Test
    void cycle_de_vie_complet() throws Exception {
        var s = register("camp-cycle@example.com");
        var created = call(post("/api/campaigns"), s, MAROC_UNE_SEMAINE);
        assertThat(created.getStatus()).isEqualTo(201);
        assertThat(created.getContentAsString()).contains("\"status\":\"DRAFT\"").contains("\"mode\":\"ASSISTED\"")
                .contains("\"countries\":[\"MA\"]").contains("\"criteriaVersion\":1").contains("\"minScore\":60");
        String id = id(created);

        var active = call(post("/api/campaigns/" + id + "/activate"), s, null);
        assertThat(active.getStatus()).isEqualTo(200);
        assertThat(active.getContentAsString()).contains("\"status\":\"ACTIVE\"").containsPattern("\"nextRunAt\":\"20");

        // Ajout d'un pays sans code ni workflow : pris en compte, version des criteres incrementee (T15)
        var updated = call(put("/api/campaigns/" + id), s, MAROC_UNE_SEMAINE.replace("[\"ma\"]", "[\"MA\",\"DE\"]"));
        assertThat(updated.getStatus()).isEqualTo(200);
        assertThat(updated.getContentAsString()).contains("\"countries\":[\"MA\",\"DE\"]").contains("\"criteriaVersion\":2")
                .contains("\"status\":\"ACTIVE\"");
        // Meme contenu renvoye : la version ne bouge pas
        var same = call(put("/api/campaigns/" + id), s, MAROC_UNE_SEMAINE.replace("[\"ma\"]", "[\"MA\",\"DE\"]"));
        assertThat(same.getContentAsString()).contains("\"criteriaVersion\":2");

        var paused = call(post("/api/campaigns/" + id + "/pause"), s, null);
        assertThat(paused.getContentAsString()).contains("\"status\":\"PAUSED\"").doesNotContain("nextRunAt\":\"");
        assertThat(call(post("/api/campaigns/" + id + "/pause"), s, null).getStatus()).isEqualTo(409);
        assertThat(call(post("/api/campaigns/" + id + "/resume"), s, null).getContentAsString()).contains("\"status\":\"ACTIVE\"");

        var copy = call(post("/api/campaigns/" + id + "/duplicate"), s, null);
        assertThat(copy.getStatus()).isEqualTo(201);
        assertThat(copy.getContentAsString()).contains("(copie)").contains("\"status\":\"DRAFT\"");

        assertThat(call(post("/api/campaigns/" + id + "/archive"), s, null).getContentAsString()).contains("\"status\":\"ARCHIVED\"");
        assertThat(call(post("/api/campaigns/" + id + "/activate"), s, null).getStatus()).isEqualTo(409);
        assertThat(call(get("/api/campaigns"), s, null).getContentAsString()).doesNotContain(id).contains("(copie)");
        assertThat(call(get("/api/campaigns?includeArchived=true"), s, null).getContentAsString()).contains(id);
        assertThat(call(get("/api/campaigns/" + id + "/executions"), s, null).getContentAsString()).contains("\"totalElements\":0");

        assertThat(call(delete("/api/campaigns/" + id), s, null).getStatus()).isEqualTo(204);
        assertThat(call(get("/api/campaigns/" + id), s, null).getStatus()).isEqualTo(404);
        assertThat(call(get("/api/account/export"), s, null).getContentAsString()).contains("campagnes").contains("(copie)");
    }

    @Test
    void isolation_entre_utilisateurs() throws Exception {
        var a = register("camp-a@example.com");
        String id = id(call(post("/api/campaigns"), a, MAROC_UNE_SEMAINE));
        var b = register("camp-b@example.com");
        assertThat(call(get("/api/campaigns/" + id), b, null).getStatus()).isEqualTo(404);
        assertThat(call(put("/api/campaigns/" + id), b, MAROC_UNE_SEMAINE).getStatus()).isEqualTo(404);
        assertThat(call(post("/api/campaigns/" + id + "/activate"), b, null).getStatus()).isEqualTo(404);
        assertThat(call(post("/api/campaigns/" + id + "/duplicate"), b, null).getStatus()).isEqualTo(404);
        assertThat(call(delete("/api/campaigns/" + id), b, null).getStatus()).isEqualTo(404);
        assertThat(call(get("/api/campaigns/" + id + "/executions"), b, null).getStatus()).isEqualTo(404);
        assertThat(call(get("/api/campaigns"), b, null).getContentAsString()).isEqualTo("[]");
        assertThat(jdbc.queryForObject("SELECT status FROM app.campaigns WHERE id = ?", String.class,
                java.util.UUID.fromString(id))).isEqualTo("DRAFT");
    }

    @Test
    void validations_lisibles() throws Exception {
        var s = register("camp-valid@example.com");
        var r = call(post("/api/campaigns"), s, """
                {"name":"Test","family":"ACADEMIC","criteria":{"geo":{"countries":["XX"]},"categories":["CDI"]},
                 "mode":"AUTOMATIC","minScore":10,"schedule":{"frequency":"WEEKLY","times":["09:00"]}}""");
        assertThat(r.getStatus()).isEqualTo(400);
        assertThat(r.getContentAsString()).contains("pays inconnu : XX").contains("CDI").contains("jour")
                .contains("score minimum");
        var past = call(post("/api/campaigns"), s, "{\"name\":\"Passée\",\"family\":\"JOB\",\"endsOn\":\"2020-01-01\"}");
        assertThat(past.getStatus()).isEqualTo(400);
        var academic = call(post("/api/campaigns"), s, """
                {"name":"Masters Allemagne Italie","family":"ACADEMIC",
                 "criteria":{"geo":{"countries":["DE","IT"]},"categories":["MASTER"],
                             "academic":{"teachingLanguages":["en"],"maxTuition":3000,"currency":"EUR","workWhileStudying":true}},
                 "schedule":{"frequency":"MANUAL"}}""");
        assertThat(academic.getStatus()).isEqualTo(201);
        assertThat(academic.getContentAsString()).contains("\"maxTuition\":3000");
        assertThat(call(get("/api/campaigns/categories"), s, null).getContentAsString()).contains("AUSBILDUNG").contains("FUNDED_PHD");
    }

    @Test
    void migration_v2_appliquee_sur_les_opportunites() {
        Integer cols = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'job_offers'
                AND column_name IN ('family','category','availability','deadline_at','last_verified_at','details')""", Integer.class);
        assertThat(cols).isEqualTo(6);
    }
}
