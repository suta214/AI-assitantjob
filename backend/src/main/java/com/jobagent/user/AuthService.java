package com.jobagent.user;

import com.jobagent.common.ApiException;
import com.jobagent.common.AuditService;
import com.jobagent.common.ErrorCode;
import com.jobagent.common.Hashing;
import com.jobagent.config.AppProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;

@Service
public class AuthService {
    private static final int MAX_FAILED = 5;
    private static final Duration LOCK = Duration.ofMinutes(15);

    private final UserRepository users;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder encoder;
    private final AuditService audit;
    private final PasswordResetMailer mailer;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();
    // Hachage factice : maintient un temps de reponse comparable lorsque le compte n'existe pas.
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordResetTokenRepository resetTokens, PasswordEncoder encoder,
                       AuditService audit, PasswordResetMailer mailer, AppProperties props) {
        this.users = users;
        this.resetTokens = resetTokens;
        this.encoder = encoder;
        this.audit = audit;
        this.mailer = mailer;
        this.props = props;
        this.dummyHash = encoder.encode("compte-inexistant");
    }

    @Transactional
    public User register(AuthDtos.RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ApiException(ErrorCode.EMAIL_TAKEN, "Un compte existe deja avec cette adresse");
        }
        User u = new User(email, encoder.encode(req.password()), req.fullName().trim());
        String admin = props.security().adminEmail();
        if (admin != null && admin.equalsIgnoreCase(email)) u.setRole(Role.ADMIN);
        users.save(u);
        audit.record(u.getId(), "USER_REGISTERED");
        return u;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public User login(AuthDtos.LoginRequest req) {
        User u = users.findByEmailIgnoreCase(normalize(req.email())).orElse(null);
        if (u == null) {
            encoder.matches(req.password(), dummyHash);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Identifiants invalides");
        }
        Instant now = Instant.now();
        if (u.getLockedUntil() != null && u.getLockedUntil().isAfter(now)) {
            throw new ApiException(ErrorCode.ACCOUNT_LOCKED, "Compte temporairement verrouille apres plusieurs echecs, reessayez plus tard");
        }
        if (!"ACTIVE".equals(u.getStatus()) || !encoder.matches(req.password(), u.getPasswordHash())) {
            int failed = u.getFailedLogins() + 1;
            u.setFailedLogins(failed);
            if (failed >= MAX_FAILED) {
                u.setLockedUntil(now.plus(LOCK));
                u.setFailedLogins(0);
                audit.record(u.getId(), "ACCOUNT_LOCKED");
            }
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Identifiants invalides");
        }
        u.setFailedLogins(0);
        u.setLockedUntil(null);
        audit.record(u.getId(), "USER_LOGIN");
        return u;
    }

    @Transactional
    public void forgotPassword(String email) {
        users.findByEmailIgnoreCase(normalize(email)).ifPresent(u -> {
            byte[] raw = new byte[32];
            random.nextBytes(raw);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
            resetTokens.save(new PasswordResetToken(u.getId(), Hashing.sha256(token), Instant.now().plus(Duration.ofMinutes(30))));
            audit.record(u.getId(), "PASSWORD_RESET_REQUESTED");
            mailer.sendResetLink(u.getEmail(), props.publicUrl() + "/reset-password?token=" + token);
        });
    }

    @Transactional
    public void resetPassword(AuthDtos.ResetRequest req) {
        PasswordResetToken t = resetTokens.findByTokenHash(Hashing.sha256(req.token()))
                .filter(x -> x.getUsedAt() == null && x.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new ApiException(ErrorCode.BAD_REQUEST, "Lien de reinitialisation invalide ou expire"));
        User u = users.findById(t.getUserId()).orElseThrow(() -> ApiException.notFound("Compte"));
        u.setPasswordHash(encoder.encode(req.newPassword()));
        u.setFailedLogins(0);
        u.setLockedUntil(null);
        t.setUsedAt(Instant.now());
        audit.record(u.getId(), "PASSWORD_RESET");
    }

    @Transactional(readOnly = true)
    public User get(java.util.UUID id) {
        return users.findById(id).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "Session invalide"));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
