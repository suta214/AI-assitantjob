package com.jobagent.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/** Chiffrement AES-256-GCM des jetons OAuth stockes en base. */
@Component
public class TokenCipher {
    private static final Logger log = LoggerFactory.getLogger(TokenCipher.class);
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public TokenCipher(AppProperties props) {
        String raw = props.security().encryptionKey();
        byte[] bytes = null;
        if (raw != null && !raw.isBlank()) {
            try {
                bytes = Base64.getDecoder().decode(raw.trim());
            } catch (IllegalArgumentException e) {
                bytes = null;
            }
        }
        if (bytes == null || bytes.length != 32) {
            log.warn("JOBAGENT_ENCRYPTION_KEY absente ou invalide (32 octets en Base64 attendus) : la connexion Gmail est desactivee.");
            this.key = null;
        } else {
            this.key = new SecretKeySpec(bytes, "AES");
        }
    }

    public boolean available() { return key != null; }

    public String encrypt(String plain) {
        requireKey();
        try {
            byte[] iv = new byte[12];
            random.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] enc = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(12 + enc.length).put(iv).put(enc).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Chiffrement impossible", e);
        }
    }

    public String decrypt(String encoded) {
        requireKey();
        try {
            byte[] all = Base64.getDecoder().decode(encoded);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, all, 0, 12));
            return new String(c.doFinal(all, 12, all.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Dechiffrement impossible", e);
        }
    }

    private void requireKey() {
        if (key == null) throw new IllegalStateException("Cle de chiffrement non configuree");
    }
}
