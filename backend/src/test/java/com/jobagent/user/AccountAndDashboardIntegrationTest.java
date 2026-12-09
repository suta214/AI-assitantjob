package com.jobagent.user;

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

import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Tableau de bord, notifications, export et suppression RGPD, avec isolation entre deux comptes fictifs. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountAndDashboardIntegrationTest {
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

    @Test
    void dashboardVideAfficheDesZerosEtAgentArrete() throws Exception {
        var s = register("dash-test@example.com");
        var body = mvc.perform(get("/api/dashboard").cookie(csrf, s)).andReturn().getResponse();
        assertThat(body.getStatus()).isEqualTo(200);
        assertThat(body.getContentAsString()).contains("\"offersDetected\":0").contains("\"status\":\"STOPPED\"")
                .contains("\"mode\":\"ASSISTED\"");
    }

    @Test
    void notificationsIsoleesEntreUtilisateurs() throws Exception {
        var a = register("notif-a@example.com");
        UUID idA = jdbc.queryForObject("SELECT id FROM app.users WHERE email='notif-a@example.com'", UUID.class);
        UUID notif = UUID.randomUUID();
        jdbc.update("INSERT INTO app.notifications (id, user_id, type, title, body, is_read, created_at) VALUES (?,?,'INFO','Test','Corps',FALSE,CURRENT_TIMESTAMP)", notif, idA);
        var b = register("notif-b@example.com");

        assertThat(mvc.perform(get("/api/notifications").cookie(csrf, b)).andReturn().getResponse().getContentAsString()).isEqualTo("[]");
        int other = mvc.perform(post("/api/notifications/" + notif + "/read").cookie(csrf, b).header("X-XSRF-TOKEN", csrf.getValue()))
                .andReturn().getResponse().getStatus();
        assertThat(other).as("B ne peut pas modifier la notification de A").isEqualTo(404);
        assertThat(mvc.perform(get("/api/notifications").cookie(csrf, a)).andReturn().getResponse().getContentAsString()).contains("Test");
    }

    @Test
    void exportPuisSuppressionDuCompte() throws Exception {
        var s = register("rgpd-test@example.com");
        var export = mvc.perform(get("/api/account/export").cookie(csrf, s)).andReturn().getResponse();
        assertThat(export.getStatus()).isEqualTo(200);
        assertThat(export.getContentAsString()).contains("rgpd-test@example.com").doesNotContain("password_hash");

        int wrong = mvc.perform(delete("/api/account").cookie(csrf, s).header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"mauvais\"}")).andReturn().getResponse().getStatus();
        assertThat(wrong).isEqualTo(401);

        int ok = mvc.perform(delete("/api/account").cookie(csrf, s).header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"Fictif-Test-123!\"}")).andReturn().getResponse().getStatus();
        assertThat(ok).isEqualTo(204);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM app.users WHERE email='rgpd-test@example.com'", Long.class)).isZero();
        // La session d'un compte supprime n'est plus acceptee
        assertThat(mvc.perform(get("/api/auth/me").cookie(s)).andReturn().getResponse().getStatus()).isEqualTo(401);
    }
}
