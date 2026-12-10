package com.jobagent.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.jobagent.common.Json;
import com.jobagent.job.CollectionService;
import com.jobagent.job.CollectionService.CollectResult;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/**
 * Parcours complet d'une candidature (donnees fictives, redaction par modeles, envoi DRY_RUN : aucun e-mail ne part) :
 * preparation, controle, validation, envoi, et mode automatique d'une campagne.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApplicationFlowIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ReminderJob reminders;
    @Autowired ReplyPoller replies;
    @MockitoBean CollectionService collection;

    private Cookie csrf;

    private static Cookie cookie(MockHttpServletResponse r, String name) {
        return Arrays.stream(r.getCookies()).filter(c -> c.getName().equals(name) && c.getMaxAge() != 0).findFirst().orElse(null);
    }

    private Cookie register(String email) throws Exception {
        csrf = cookie(mvc.perform(get("/api/auth/csrf")).andReturn().getResponse(), "XSRF-TOKEN");
        var r = mvc.perform(post("/api/auth/register").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"Fictif-Test-123!\",\"fullName\":\"Candidate Fictive\"}"))
                .andReturn().getResponse();
        return cookie(r, "JA_SESSION");
    }

    private MockHttpServletResponse call(MockHttpServletRequestBuilder b, Cookie session, String body) throws Exception {
        b = b.cookie(csrf, session).header("X-XSRF-TOKEN", csrf.getValue());
        if (body != null) b = b.contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(b).andReturn().getResponse();
    }

    private static JsonNode json(MockHttpServletResponse r) throws Exception {
        return Json.MAPPER.readTree(r.getContentAsString());
    }

    private void uploadCv(Cookie s) throws Exception {
        var file = new MockMultipartFile("file", "cv-fictif.pdf", "application/pdf", LetterPdf.render("CV fictif\nCandidate Fictive\nJava"));
        var r = mvc.perform(multipart("/api/documents").file(file).param("type", "CV")
                .cookie(csrf, s).header("X-XSRF-TOKEN", csrf.getValue())).andReturn().getResponse();
        assertThat(r.getStatus()).as(r.getContentAsString()).isIn(200, 201);
    }

    private UUID importJob(Cookie s, String title, String recipient) throws Exception {
        String body = """
                {"url":"https://example.com/offres/%s","title":"%s","company":"Société Fictive","location":"Rabat",
                 "country":"MA","description":"Poste fictif de test. Vous travaillerez en équipe sur des projets web.",
                 "recipientEmail":%s,"contractType":"CDI","remoteType":"ONSITE"}"""
                .formatted(UUID.randomUUID(), title, recipient == null ? "null" : "\"" + recipient + "\"");
        var r = call(post("/api/jobs/import"), s, body);
        assertThat(r.getStatus()).as(r.getContentAsString()).isIn(200, 201);
        return UUID.fromString(json(r).path("id").asText());
    }

    @Test
    void preparation_validation_envoi_en_mode_test() throws Exception {
        Cookie s = register("dossier-test@example.com");
        uploadCv(s);
        UUID job = importJob(s, "Développeuse web (offre fictive)", "rh@example.com");

        // 1. Preparation : dossier redige, CV joint, en attente de validation
        var created = call(post("/api/applications"), s, "{\"jobId\":\"" + job + "\"}");
        assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
        JsonNode d = json(created);
        String id = d.path("id").asText();
        assertThat(d.path("status").asText()).isEqualTo("PENDING_APPROVAL");
        assertThat(d.path("coverLetter").asText()).isNotBlank();
        assertThat(d.path("channel").asText()).isEqualTo("EMAIL");
        assertThat(d.path("baseCv").path("filename").asText()).isNotBlank();
        assertThat(d.path("violations")).isEmpty();
        assertThat(call(post("/api/applications"), s, "{\"jobId\":\"" + job + "\"}").getStatus()).isEqualTo(409);

        // 2. Envoi refuse sans validation
        assertThat(call(post("/api/applications/" + id + "/send"), s, null).getStatus()).isEqualTo(409);

        // 3. Une affirmation inventee (competence absente du profil) bloque la validation
        String edited = """
                {"coverLetter":"Je maitrise Kubernetes depuis 10 ans.","emailSubject":"Candidature","emailBody":"Bonjour",
                 "answers":[],"cvVariant":"","recipient":"rh@example.com","attachmentIds":[%s]}"""
                .formatted(d.path("attachments").get(0).path("id").toString());
        JsonNode e = json(call(put("/api/applications/" + id), s, edited));
        assertThat(e.path("violations")).as(e + " // " + jdbc.queryForList("SELECT status, content_version FROM app.applications")).isNotEmpty();
        assertThat(call(post("/api/applications/" + id + "/approve"), s, "{\"contentVersion\":" + e.path("contentVersion").asInt() + "}").getStatus())
                .isEqualTo(422);

        // 4. Texte corrige, validation, envoi (DRY_RUN) : SENT, une seule fois
        String fixed = edited.replace("Je maitrise Kubernetes depuis 10 ans.", "Votre offre m'intéresse beaucoup.");
        JsonNode f = json(call(put("/api/applications/" + id), s, fixed));
        assertThat(f.path("violations")).isEmpty();
        var approved = call(post("/api/applications/" + id + "/approve"), s, "{\"contentVersion\":" + f.path("contentVersion").asInt() + "}");
        assertThat(json(approved).path("status").asText()).isEqualTo("APPROVED");
        var sent = call(post("/api/applications/" + id + "/send").header("Idempotency-Key", "cle-test-1"), s, null);
        JsonNode sj = json(sent);
        assertThat(sj.path("status").asText()).as(sent.getContentAsString()).isEqualTo("SENT");
        assertThat(sj.path("externalId").asText()).startsWith("dryrun-");
        assertThat(sj.path("history").toString()).contains("APPLICATION_SENT").contains("mode test");
        assertThat(call(post("/api/applications/" + id + "/send").header("Idempotency-Key", "cle-test-1"), s, null).getStatus()).isEqualTo(409);

        // 5. Offre sans adresse e-mail : dossier prepare, envoi refuse, « j'ai postule moi-meme »
        UUID manualJob = importJob(s, "Développeur Java (offre fictive)", null);
        JsonNode m = json(call(post("/api/applications"), s, "{\"jobId\":\"" + manualJob + "\"}"));
        assertThat(m.path("channel").asText()).isEqualTo("MANUAL");
        assertThat(m.path("warnings").toString()).contains("postulez depuis le lien");
        var self = call(post("/api/applications/" + m.path("id").asText() + "/status"), s, "{\"status\":\"SENT\"}");
        assertThat(json(self).path("status").asText()).isEqualTo("SENT");

        // 6. Liste et isolation : un autre compte ne voit pas ces dossiers
        assertThat(json(call(get("/api/applications"), s, null)).path("totalElements").asInt()).isEqualTo(2);
        Cookie other = register("dossier-autre@example.com");
        assertThat(call(get("/api/applications/" + id), other, null).getStatus()).isEqualTo(404);
    }

    @Test
    void campagne_automatique_envoie_seule_dans_les_quotas() throws Exception {
        Cookie s = register("auto-test@example.com");
        uploadCv(s);
        UUID withMail = importJob(s, "Développeur Java junior (fictif)", "jobs@example.com");
        UUID withoutMail = importJob(s, "Développeur Java senior (fictif)", null);
        when(collection.collect(any(), any())).thenReturn(new CollectResult(List.of(withMail, withoutMail), 2, 2, 0, List.of()));
        // Les offres importees existent deja pour ce compte : on les detache pour que la campagne les decouvre.
        String body = """
                {"name":"Java au Maroc (auto)","family":"JOB","mode":"AUTOMATIC","minScore":50,"dailyQuota":5,"weeklyQuota":20,
                 "criteria":{"geo":{"countries":["MA"]},"titles":["Développeur"]},
                 "schedule":{"frequency":"MANUAL","times":[],"timezone":"UTC"}}""";
        var created = call(post("/api/campaigns"), s, body);
        assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
        String campaign = json(created).path("id").asText();
        jdbc.update("UPDATE app.campaigns SET min_score = 0 WHERE id = ?", UUID.fromString(campaign));
        assertThat(call(post("/api/campaigns/" + campaign + "/run"), s, null).getStatus()).isEqualTo(202);

        String summary = null;
        for (int i = 0; i < 150 && summary == null; i++) {
            List<String> rows = jdbc.queryForList("SELECT status || '|' || COALESCE(summary,'') FROM app.campaign_executions WHERE campaign_id = ?",
                    String.class, UUID.fromString(campaign));
            if (!rows.isEmpty() && !rows.get(0).startsWith("PENDING") && !rows.get(0).startsWith("RUNNING")) summary = rows.get(0);
            else Thread.sleep(100);
        }
        assertThat(summary).as(String.valueOf(jdbc.queryForList("SELECT status, channel, recipient, base_cv_id, violations, required_confirmations FROM app.applications"))).startsWith("SUCCEEDED").contains("2 préparé(s)").contains("1 envoyé(s) automatiquement")
                .contains("1 à valider");
        UUID user = jdbc.queryForObject("SELECT id FROM app.users WHERE email = 'auto-test@example.com'", UUID.class);
        assertThat(jdbc.queryForObject("SELECT status FROM app.applications WHERE user_id = ? AND job_id = ?", String.class, user, withMail))
                .isEqualTo("SENT");
        assertThat(jdbc.queryForObject("SELECT approved_by FROM app.applications WHERE user_id = ? AND job_id = ?", String.class, user, withMail))
                .isEqualTo("AGENT");
        assertThat(jdbc.queryForObject("SELECT status FROM app.applications WHERE user_id = ? AND job_id = ?", String.class, user, withoutMail))
                .isEqualTo("PENDING_APPROVAL");
    }

    @Test
    void assistant_repond_en_mode_guide_a_partir_des_vraies_donnees() throws Exception {
        Cookie s = register("assistant-test@example.com");
        uploadCv(s);
        UUID job = importJob(s, "Comptable fictif", "rh@example.com");
        call(post("/api/applications"), s, "{\"jobId\":\"" + job + "\"}");
        JsonNode r = json(call(post("/api/assistant/chat"), s, "{\"messages\":[{\"role\":\"user\",\"content\":\"Où en sont mes candidatures ?\"}]}"));
        assertThat(r.path("mode").asText()).isEqualTo("GUIDED");
        assertThat(r.path("reply").asText()).contains("1 candidature").contains("Comptable fictif");
        JsonNode c = json(call(post("/api/assistant/chat"), s, "{\"messages\":[{\"role\":\"user\",\"content\":\"Crée une campagne master en Allemagne\"}]}"));
        assertThat(c.path("campaignDraft").path("family").asText()).isEqualTo("ACADEMIC");
        assertThat(c.path("campaignDraft").path("countries").toString()).contains("DE");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM app.campaigns c JOIN app.users u ON u.id = c.user_id WHERE u.email = 'assistant-test@example.com'",
                Long.class)).as("aucune campagne creee sans confirmation").isZero();
        Cookie other = register("assistant-autre@example.com");
        JsonNode o = json(call(post("/api/assistant/chat"), other, "{\"messages\":[{\"role\":\"user\",\"content\":\"mes candidatures\"}]}"));
        assertThat(o.path("reply").asText()).doesNotContain("Comptable fictif");
    }

    @Test
    void suivi_reponses_entretien_relance_et_rappels() throws Exception {
        Cookie s = register("suivi-test@example.com");
        uploadCv(s);
        UUID job1 = importJob(s, "Analyste fictif", "rh1@example.com");
        UUID job2 = importJob(s, "Testeur fictif", "rh2@example.com");
        String a1 = sendNow(s, job1), a2 = sendNow(s, job2);

        // 1. Reponse de refus saisie : classement suggere, confirme, statut REJECTED
        var msg = call(post("/api/applications/" + a1 + "/messages"), s,
                "{\"subject\":\"Votre candidature\",\"body\":\"Nous avons le regret de vous informer que votre profil n'a pas ete retenu.\"}");
        assertThat(msg.getStatus()).as(msg.getContentAsString()).isEqualTo(201);
        JsonNode m = json(msg);
        assertThat(m.path("suggestedClassification").asText()).isEqualTo("REJECTION");
        JsonNode after = json(call(post("/api/messages/" + m.path("id").asText() + "/classification"), s, "{\"classification\":\"REJECTION\"}"));
        assertThat(after.path("status").asText()).isEqualTo("REJECTED");
        assertThat(after.path("messages")).hasSize(1);

        // 2. Entretien demain : statut INTERVIEW, present dans l'agenda, un seul rappel meme si le job repasse
        String at = Instant.now().plus(20, ChronoUnit.HOURS).toString();
        JsonNode iv = json(call(put("/api/applications/" + a2 + "/interview"), s, "{\"at\":\"" + at + "\",\"note\":\"Visio\"}"));
        assertThat(iv.path("status").asText()).isEqualTo("INTERVIEW");
        JsonNode agenda = json(call(get("/api/agenda"), s, null));
        assertThat(agenda.toString()).contains("INTERVIEW").contains("Testeur fictif");
        UUID user = jdbc.queryForObject("SELECT id FROM app.users WHERE email = 'suivi-test@example.com'", UUID.class);
        reminders.run(Instant.now());
        reminders.run(Instant.now());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM app.notifications WHERE user_id = ? AND type = 'REMINDER' AND title LIKE 'Entretien%'",
                Long.class, user)).isEqualTo(1L);

        // 3. Relance : candidature envoyee il y a 8 jours sans reponse
        UUID job3 = importJob(s, "Integrateur fictif", "rh3@example.com");
        String a3 = sendNow(s, job3);
        jdbc.update("UPDATE app.applications SET sent_at = ? WHERE id = ?", java.sql.Timestamp.from(Instant.now().minus(8, ChronoUnit.DAYS)), UUID.fromString(a3));
        assertThat(json(call(get("/api/applications/" + a3), s, null)).path("followUpDue").asBoolean()).isTrue();
        JsonNode draft = json(call(post("/api/applications/" + a3 + "/follow-up/draft"), s, null));
        assertThat(draft.path("body").asText()).contains("Integrateur fictif");
        var fu = call(post("/api/applications/" + a3 + "/follow-up/send").header("Idempotency-Key", "relance-1"), s, draft.toString());
        assertThat(fu.getStatus()).as(fu.getContentAsString()).isEqualTo(200);
        call(post("/api/applications/" + a3 + "/follow-up/send").header("Idempotency-Key", "relance-1"), s, draft.toString());
        JsonNode d3 = json(call(get("/api/applications/" + a3), s, null));
        assertThat(d3.path("followUpDue").asBoolean()).isFalse();
        assertThat(d3.path("messages")).hasSize(1);
        assertThat(d3.path("messages").get(0).path("direction").asText()).isEqualTo("OUTBOUND");

        // 4. Isolation : un autre compte ne voit ni le message ni l'agenda
        Cookie other = register("suivi-autre@example.com");
        assertThat(call(post("/api/messages/" + m.path("id").asText() + "/classification"), other, "{\"classification\":\"OTHER\"}").getStatus()).isEqualTo(404);
        assertThat(json(call(get("/api/agenda"), other, null))).isEmpty();
    }

    @Test
    void reponses_gmail_lues_une_seule_fois() throws Exception {
        Cookie s = register("gmail-test@example.com");
        uploadCv(s);
        UUID job = importJob(s, "Juriste fictif", "rh@example.com");
        String id = sendNow(s, job);
        UUID user = jdbc.queryForObject("SELECT id FROM app.users WHERE email = 'gmail-test@example.com'", UUID.class);
        var in = List.of(new com.jobagent.mail.InboundMessage("gm-1", "rh@example.com", "Invitation", "Nous souhaitons vous proposer un entretien mardi.", Instant.now()));
        assertThat(replies.ingest(UUID.fromString(id), user, in)).isEqualTo(1);
        assertThat(replies.ingest(UUID.fromString(id), user, in)).isZero();
        JsonNode d = json(call(get("/api/applications/" + id), s, null));
        assertThat(d.path("messages")).hasSize(1);
        assertThat(d.path("messages").get(0).path("suggestedClassification").asText()).isEqualTo("INTERVIEW");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM app.notifications WHERE user_id = ? AND title LIKE 'Nouvelle r%'", Long.class, user)).isEqualTo(1L);
    }

    private String sendNow(Cookie s, UUID job) throws Exception {
        JsonNode d = json(call(post("/api/applications"), s, "{\"jobId\":\"" + job + "\"}"));
        String id = d.path("id").asText();
        JsonNode ap = json(call(post("/api/applications/" + id + "/approve"), s, "{\"contentVersion\":" + d.path("contentVersion").asInt() + "}"));
        assertThat(ap.path("status").asText()).as(ap.toString()).isEqualTo("APPROVED");
        JsonNode sent = json(call(post("/api/applications/" + id + "/send"), s, null));
        assertThat(sent.path("status").asText()).as(sent.toString()).isEqualTo("SENT");
        return id;
    }
}
