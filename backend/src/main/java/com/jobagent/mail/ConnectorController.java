package com.jobagent.mail;

import com.jobagent.ai.LlmClient;
import com.jobagent.common.ApiException;
import com.jobagent.common.AuditService;
import com.jobagent.common.ErrorCode;
import com.jobagent.config.AppProperties;
import com.jobagent.config.CurrentUser;
import com.jobagent.config.JwtService;
import com.jobagent.config.TokenCipher;
import com.jobagent.user.ConsentService;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/connectors")
public class ConnectorController {
    private static final Logger log = LoggerFactory.getLogger(ConnectorController.class);

    public record GmailState(boolean available, boolean connected, String email, Instant connectedAt, boolean canRead) {}

    public record LlmState(String provider, String model, boolean configured) {}

    public record Connectors(GmailState gmail, LlmState llm, String mailMode) {}

    private final GmailClient gmail;
    private final GmailConnectionRepository connections;
    private final TokenCipher cipher;
    private final JwtService jwt;
    private final ConsentService consents;
    private final AuditService audit;
    private final LlmClient llm;
    private final MailGateway gateway;
    private final AppProperties props;

    public ConnectorController(GmailClient gmail, GmailConnectionRepository connections, TokenCipher cipher,
                               JwtService jwt, ConsentService consents, AuditService audit, LlmClient llm,
                               MailGateway gateway, AppProperties props) {
        this.gmail = gmail;
        this.connections = connections;
        this.cipher = cipher;
        this.jwt = jwt;
        this.consents = consents;
        this.audit = audit;
        this.llm = llm;
        this.gateway = gateway;
        this.props = props;
    }

    @GetMapping
    public Connectors get() {
        UUID userId = CurrentUser.id();
        GmailConnection c = connections.findById(userId).orElse(null);
        return new Connectors(
                new GmailState(gmail.available(), c != null, c == null ? null : c.getEmail(),
                        c == null ? null : c.getConnectedAt(), c != null && c.canRead()),
                new LlmState(llm.provider(), llm.model(), llm.configured() && !"template".equals(llm.provider())),
                gateway.mode());
    }

    @GetMapping("/gmail/authorize")
    public Map<String, String> authorize() {
        if (!gmail.available()) {
            throw new ApiException(ErrorCode.CONNECTOR_UNAVAILABLE,
                    "Connexion Gmail non configuree sur le serveur (identifiants Google ou cle de chiffrement manquants)");
        }
        UUID userId = CurrentUser.id();
        boolean read = consents.get(userId).isMailboxReading();
        return Map.of("url", gmail.authorizeUrl(jwt.issueState(userId, "gmail-oauth"), read));
    }

    @GetMapping("/gmail/callback")
    @Transactional
    public void callback(@RequestParam(required = false) String code, @RequestParam(required = false) String state,
                         @RequestParam(required = false) String error, HttpServletResponse res) throws IOException {
        String base = props.publicUrl() + "/settings?gmail=";
        UUID userId = jwt.parseState(state, "gmail-oauth").orElse(null);
        if (error != null || code == null || userId == null || !userId.equals(CurrentUser.id())) {
            res.sendRedirect(base + "error");
            return;
        }
        try {
            String[] r = gmail.exchangeCode(code);
            GmailConnection c = connections.findById(userId).orElse(null);
            if (c != null) connections.delete(c);
            connections.flush();
            connections.save(new GmailConnection(userId, r[0], cipher.encrypt(r[1]), r[2]));
            audit.record(userId, "GMAIL_CONNECTED");
            res.sendRedirect(base + "connected");
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            log.warn("Echec de connexion Gmail : {}", e.getClass().getSimpleName());
            res.sendRedirect(base + "error");
        }
    }

    @DeleteMapping("/gmail")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void disconnect() {
        UUID userId = CurrentUser.id();
        connections.findById(userId).ifPresent(c -> {
            gmail.revoke(c);
            connections.delete(c);
            audit.record(userId, "GMAIL_DISCONNECTED");
        });
    }
}
