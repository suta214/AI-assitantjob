package com.jobagent.mail;

import com.fasterxml.jackson.databind.JsonNode;
import com.jobagent.common.Json;
import com.jobagent.config.AppProperties;
import com.jobagent.config.TokenCipher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Appels OAuth Google et API Gmail (REST). Les jetons sont chiffres au repos et ne sont jamais journalises. */
@Component
public class GmailClient {
    static final String AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    static final String REVOKE_URL = "https://oauth2.googleapis.com/revoke";
    static final String USERINFO_URL = "https://openidconnect.googleapis.com/v1/userinfo";
    static final String API = "https://gmail.googleapis.com/gmail/v1/users/me";
    public static final String SCOPE_SEND = "https://www.googleapis.com/auth/gmail.send";
    public static final String SCOPE_READ = "https://www.googleapis.com/auth/gmail.readonly";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final AppProperties.Mail cfg;
    private final TokenCipher cipher;
    private final GmailConnectionRepository connections;
    private final TransactionTemplate tx;

    public GmailClient(AppProperties props, TokenCipher cipher, GmailConnectionRepository connections, TransactionTemplate tx) {
        this.cfg = props.mail();
        this.cipher = cipher;
        this.connections = connections;
        this.tx = tx;
    }

    public boolean available() {
        return cfg.googleConfigured() && cipher.available();
    }

    public String authorizeUrl(String state, boolean read) {
        String scopes = "openid email " + SCOPE_SEND + (read ? " " + SCOPE_READ : "");
        return AUTH_URL + "?response_type=code&access_type=offline&prompt=consent&include_granted_scopes=false"
                + "&client_id=" + enc(cfg.googleClientId()) + "&redirect_uri=" + enc(cfg.googleRedirectUri())
                + "&scope=" + enc(scopes) + "&state=" + enc(state);
    }

    /** Echange le code d'autorisation, retourne (email, refreshToken, scopes). */
    public String[] exchangeCode(String code) throws IOException, InterruptedException {
        JsonNode tok = postForm(TOKEN_URL, Map.of("code", code, "client_id", cfg.googleClientId(),
                "client_secret", cfg.googleClientSecret(), "redirect_uri", cfg.googleRedirectUri(),
                "grant_type", "authorization_code"));
        String refresh = tok.path("refresh_token").asText(null);
        String access = tok.path("access_token").asText(null);
        if (refresh == null || access == null) throw new IOException("Jeton OAuth incomplet");
        HttpRequest req = HttpRequest.newBuilder(URI.create(USERINFO_URL)).timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + access).GET().build();
        JsonNode info = Json.MAPPER.readTree(http.send(req, HttpResponse.BodyHandlers.ofString()).body());
        return new String[]{info.path("email").asText(""), refresh, tok.path("scope").asText("")};
    }

    public void revoke(GmailConnection c) {
        try {
            postForm(REVOKE_URL, Map.of("token", cipher.decrypt(c.getRefreshTokenEnc())));
        } catch (Exception ignored) {
            // La suppression locale des jetons a lieu dans tous les cas.
        }
    }

    public SendResult send(UUID userId, OutgoingMail mail) {
        GmailConnection c = connections.findById(userId).orElse(null);
        if (c == null) return SendResult.rejected("Gmail non connecte");
        String raw;
        String token;
        try {
            token = accessToken(c);
            raw = Base64.getUrlEncoder().withoutPadding().encodeToString(MimeBuilder.build(c.getEmail(), mail));
        } catch (Exception e) {
            return SendResult.rejected("Preparation de l'envoi impossible : " + e.getClass().getSimpleName());
        }
        Map<String, Object> body = new HashMap<>();
        body.put("raw", raw);
        if (mail.threadId() != null) body.put("threadId", mail.threadId());
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(API + "/messages/send"))
                    .timeout(Duration.ofSeconds(45))
                    .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(Json.write(body))).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 200) {
                JsonNode n = Json.MAPPER.readTree(res.body());
                return SendResult.sent(n.path("id").asText(), n.path("threadId").asText(null));
            }
            if (res.statusCode() >= 500) return SendResult.uncertain("Erreur Gmail HTTP " + res.statusCode());
            return SendResult.rejected("Envoi refuse par Gmail (HTTP " + res.statusCode() + ")");
        } catch (HttpTimeoutException e) {
            return SendResult.uncertain("Delai depasse lors de l'envoi");
        } catch (IOException e) {
            return SendResult.uncertain("Erreur reseau lors de l'envoi");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return SendResult.uncertain("Envoi interrompu");
        }
    }

    public List<InboundMessage> readThread(UUID userId, String threadId) throws IOException, InterruptedException {
        GmailConnection c = connections.findById(userId).orElse(null);
        if (c == null || !c.canRead() || threadId == null) return List.of();
        HttpRequest req = HttpRequest.newBuilder(URI.create(API + "/threads/" + enc(threadId)
                        + "?format=metadata&metadataHeaders=From&metadataHeaders=Subject"))
                .timeout(Duration.ofSeconds(30)).header("Authorization", "Bearer " + accessToken(c)).GET().build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 404) return List.of();
        if (res.statusCode() >= 400) throw new IOException("Lecture Gmail HTTP " + res.statusCode());
        List<InboundMessage> out = new ArrayList<>();
        for (JsonNode m : Json.MAPPER.readTree(res.body()).path("messages")) {
            String from = "", subject = "";
            for (JsonNode h : m.path("payload").path("headers")) {
                if ("From".equalsIgnoreCase(h.path("name").asText())) from = h.path("value").asText();
                if ("Subject".equalsIgnoreCase(h.path("name").asText())) subject = h.path("value").asText();
            }
            if (from.toLowerCase(Locale.ROOT).contains(c.getEmail().toLowerCase(Locale.ROOT))) continue; // nos propres envois
            out.add(new InboundMessage(m.path("id").asText(), from, subject, m.path("snippet").asText(""),
                    Instant.ofEpochMilli(m.path("internalDate").asLong(System.currentTimeMillis()))));
        }
        return out;
    }

    private String accessToken(GmailConnection c) throws IOException, InterruptedException {
        if (c.getAccessTokenEnc() != null && c.getAccessExpiresAt() != null
                && c.getAccessExpiresAt().isAfter(Instant.now().plusSeconds(60))) {
            return cipher.decrypt(c.getAccessTokenEnc());
        }
        JsonNode tok = postForm(TOKEN_URL, Map.of("client_id", cfg.googleClientId(), "client_secret", cfg.googleClientSecret(),
                "refresh_token", cipher.decrypt(c.getRefreshTokenEnc()), "grant_type", "refresh_token"));
        String access = tok.path("access_token").asText(null);
        if (access == null) throw new IOException("Renouvellement du jeton Gmail impossible (acces revoque ?)");
        Instant exp = Instant.now().plusSeconds(tok.path("expires_in").asLong(3000));
        String encAccess = cipher.encrypt(access);
        tx.executeWithoutResult(s -> connections.findById(c.getUserId()).ifPresent(x -> x.setAccess(encAccess, exp)));
        return access;
    }

    private JsonNode postForm(String url, Map<String, String> form) throws IOException, InterruptedException {
        StringJoiner sj = new StringJoiner("&");
        form.forEach((k, v) -> sj.add(enc(k) + "=" + enc(v)));
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(sj.toString())).build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 400) throw new IOException("OAuth HTTP " + res.statusCode());
        return res.body().isBlank() ? Json.MAPPER.createObjectNode() : Json.MAPPER.readTree(res.body());
    }

    private static String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }
}
