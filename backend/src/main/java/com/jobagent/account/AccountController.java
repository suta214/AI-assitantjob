package com.jobagent.account;

import com.jobagent.common.ApiException;
import com.jobagent.common.AuditService;
import com.jobagent.common.ErrorCode;
import com.jobagent.config.CurrentUser;
import com.jobagent.config.SessionCookies;
import com.jobagent.document.DocumentStorage;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Droits RGPD / loi 09-08 : export et suppression des donnees personnelles. */
@RestController
@RequestMapping("/api/account")
public class AccountController {
    private static final Logger log = LoggerFactory.getLogger(AccountController.class);

    public record DeleteRequest(@NotBlank String password) {}

    /** Tables exportees, filtrees par user_id. Les secrets (hash, jetons OAuth) ne sont jamais exportes. */
    private static final Map<String, String> EXPORT = new LinkedHashMap<>();
    static {
        EXPORT.put("compte", "SELECT id, email, full_name, role, onboarding_completed, created_at FROM app.users WHERE id = ?");
        EXPORT.put("consentements", "SELECT * FROM app.consents WHERE user_id = ?");
        EXPORT.put("profil", "SELECT data, updated_at FROM app.profiles WHERE user_id = ?");
        EXPORT.put("preferences", "SELECT data, updated_at FROM app.preferences WHERE user_id = ?");
        EXPORT.put("documents", "SELECT id, type, filename, mime_type, size_bytes, version, created_at FROM app.documents WHERE user_id = ?");
        EXPORT.put("offres_importees", "SELECT id, title, company, canonical_url, collected_at FROM app.job_offers WHERE owner_user_id = ?");
        EXPORT.put("campagnes", "SELECT id, name, family, status, mode, criteria, criteria_version, schedule, min_score, daily_quota, weekly_quota, document_ids, starts_on, ends_on, created_at, updated_at FROM app.campaigns WHERE user_id = ?");
        EXPORT.put("executions_campagnes", "SELECT * FROM app.campaign_executions WHERE user_id = ?");
        EXPORT.put("analyses", "SELECT * FROM app.matches WHERE user_id = ?");
        EXPORT.put("candidatures", "SELECT * FROM app.applications WHERE user_id = ?");
        EXPORT.put("notifications", "SELECT * FROM app.notifications WHERE user_id = ?");
        EXPORT.put("journal", "SELECT action, entity_type, entity_id, occurred_at FROM app.audit_events WHERE user_id = ?");
    }

    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final DocumentStorage storage;
    private final SessionCookies cookies;
    private final AuditService audit;

    public AccountController(JdbcTemplate jdbc, PasswordEncoder encoder, DocumentStorage storage,
                             SessionCookies cookies, AuditService audit) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.storage = storage;
        this.cookies = cookies;
        this.audit = audit;
    }

    @GetMapping("/export")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> export() {
        UUID u = CurrentUser.id();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("format", "opportunityai-export-v1");
        EXPORT.forEach((k, sql) -> out.put(k, jdbc.queryForList(sql, u)));
        audit.record(u, "ACCOUNT_EXPORTED");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"opportunityai-export.json\"")
                .contentType(MediaType.APPLICATION_JSON).body(out);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@Valid @RequestBody DeleteRequest req, HttpServletResponse res) {
        UUID u = CurrentUser.id();
        String hash = jdbc.queryForObject("SELECT password_hash FROM app.users WHERE id = ?", String.class, u);
        if (hash == null || !encoder.matches(req.password(), hash)) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Mot de passe incorrect");
        }
        List<String> keys = jdbc.queryForList("SELECT storage_key FROM app.documents WHERE user_id = ?", String.class, u);
        // Journal d.audit conserve mais anonymise (aucun lien vers la personne).
        jdbc.update("UPDATE app.audit_events SET user_id = NULL, metadata = NULL WHERE user_id = ?", u);
        // Les tables liees sont supprimees en cascade (ON DELETE CASCADE).
        jdbc.update("DELETE FROM app.users WHERE id = ?", u);
        // Trace minimale sans donnee personnelle (pas d'email).
        jdbc.update("INSERT INTO app.audit_events (id, user_id, action, occurred_at) VALUES (?, NULL, 'ACCOUNT_DELETED', CURRENT_TIMESTAMP)",
                UUID.randomUUID());
        for (String k : keys) {
            try {
                storage.delete(k);
            } catch (RuntimeException e) {
                log.warn("Fichier de document non supprime (cle masquee) : {}", e.getClass().getSimpleName());
            }
        }
        cookies.clear(res);
    }
}
