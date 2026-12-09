package com.jobagent.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Service
public class JwtService {
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private final SecretKey key;
    private final Duration sessionDuration;

    public JwtService(AppProperties props) {
        String secret = props.security().jwtSecret();
        if (secret == null || secret.length() < 32) {
            byte[] random = new byte[48];
            new SecureRandom().nextBytes(random);
            secret = Base64.getEncoder().encodeToString(random);
            log.warn("JOBAGENT_JWT_SECRET absent ou trop court : secret ephemere genere (les sessions ne survivront pas a un redemarrage).");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.sessionDuration = Duration.ofHours(Math.max(1, props.security().sessionHours()));
    }

    public Duration sessionDuration() { return sessionDuration; }

    public String issueSession(UUID userId, String email, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("role", role)
                .claim("typ", "session")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(sessionDuration)))
                .signWith(key)
                .compact();
    }

    public Optional<AuthUser> parseSession(String token) {
        return parse(token, "session").map(c -> new AuthUser(UUID.fromString(c.getSubject()),
                c.get("email", String.class), c.get("role", String.class)));
    }

    /** Jeton court signe utilise comme parametre "state" OAuth. */
    public String issueState(UUID userId, String purpose) {
        Instant now = Instant.now();
        return Jwts.builder().subject(userId.toString()).claim("typ", purpose)
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now)).expiration(Date.from(now.plus(Duration.ofMinutes(10))))
                .signWith(key).compact();
    }

    public Optional<UUID> parseState(String token, String purpose) {
        return parse(token, purpose).map(c -> UUID.fromString(c.getSubject()));
    }

    private Optional<Claims> parse(String token, String type) {
        if (token == null || token.isBlank()) return Optional.empty();
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!type.equals(claims.get("typ", String.class))) return Optional.empty();
            return Optional.of(claims);
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
