package com.jobagent.user;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Parcours d'authentification reel (filtres de securite inclus), base H2 de test, compte fictif. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowIntegrationTest {
    @Autowired MockMvc mvc;

    private static Cookie cookie(MockHttpServletResponse r, String name) {
        return Arrays.stream(r.getCookies()).filter(c -> c.getName().equals(name) && c.getMaxAge() != 0)
                .findFirst().orElse(null);
    }

    @Test
    void inscriptionPuisRequetesAuthentifieesPuisDeconnexion() throws Exception {
        var csrf = cookie(mvc.perform(get("/api/auth/csrf")).andReturn().getResponse(), "XSRF-TOKEN");
        assertThat(csrf).isNotNull();

        // Sans en-tete CSRF : refuse
        int sansCsrf = mvc.perform(post("/api/auth/register").cookie(csrf).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andReturn().getResponse().getStatus();
        assertThat(sansCsrf).isEqualTo(403);

        var reg = mvc.perform(post("/api/auth/register").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"it-test@example.com\",\"password\":\"Fictif-Test-123!\",\"fullName\":\"Test IT\"}"))
                .andReturn().getResponse();
        assertThat(reg.getStatus()).isEqualTo(201);
        var session = cookie(reg, "JA_SESSION");
        assertThat(session).isNotNull();
        assertThat(session.isHttpOnly()).isTrue();

        // Requete authentifiee : le jeton CSRF ne doit pas etre efface (regression L0)
        var me = mvc.perform(get("/api/auth/me").cookie(csrf, session)).andReturn().getResponse();
        assertThat(me.getStatus()).isEqualTo(200);
        assertThat(Arrays.stream(me.getCookies()).noneMatch(c -> c.getName().equals("XSRF-TOKEN") && c.getMaxAge() == 0))
                .as("le cookie XSRF-TOKEN ne doit pas etre supprime").isTrue();

        // Une seconde ecriture authentifiee doit passer avec le meme jeton
        int logout = mvc.perform(post("/api/auth/logout").cookie(csrf, session).header("X-XSRF-TOKEN", csrf.getValue()))
                .andReturn().getResponse().getStatus();
        assertThat(logout).isEqualTo(204);
    }

    @Test
    void mauvaisMotDePasseRefuse() throws Exception {
        var csrf = cookie(mvc.perform(get("/api/auth/csrf")).andReturn().getResponse(), "XSRF-TOKEN");
        int status = mvc.perform(post("/api/auth/login").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"inconnu@example.com\",\"password\":\"mauvais-mot-de-passe\"}"))
                .andReturn().getResponse().getStatus();
        assertThat(status).isEqualTo(401);
    }

    @Test
    void routeInterneRefuseSansJeton() throws Exception {
        int status = mvc.perform(post("/internal/agent/tick")).andReturn().getResponse().getStatus();
        assertThat(status).isIn(401, 403);
    }

    @Test
    void apiProtegeeSansSession() throws Exception {
        assertThat(mvc.perform(get("/api/profile")).andReturn().getResponse().getStatus()).isEqualTo(401);
    }
}
