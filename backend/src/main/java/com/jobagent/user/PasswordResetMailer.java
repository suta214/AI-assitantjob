package com.jobagent.user;

import com.jobagent.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Envoi du lien de reinitialisation via le SMTP systeme (si configure).
 * Sans SMTP, le lien n'est journalise qu'en developpement (JOBAGENT_LOG_RESET_LINKS=true).
 */
@Component
public class PasswordResetMailer {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetMailer.class);
    private final ObjectProvider<JavaMailSender> sender;
    private final AppProperties props;
    private final String smtpHost;

    public PasswordResetMailer(ObjectProvider<JavaMailSender> sender, AppProperties props,
                               org.springframework.core.env.Environment env) {
        this.sender = sender;
        this.props = props;
        this.smtpHost = env.getProperty("spring.mail.host", "");
    }

    public void sendResetLink(String to, String link) {
        JavaMailSender mail = sender.getIfAvailable();
        if (mail != null && !smtpHost.isBlank()) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setTo(to);
                if (props.mail().fromSystem() != null && !props.mail().fromSystem().isBlank()) {
                    msg.setFrom(props.mail().fromSystem());
                }
                msg.setSubject("JobAgent AI - reinitialisation du mot de passe");
                msg.setText("Bonjour,\n\nPour choisir un nouveau mot de passe, ouvrez ce lien (valable 30 minutes) :\n"
                        + link + "\n\nSi vous n'etes pas a l'origine de cette demande, ignorez ce message.");
                mail.send(msg);
                return;
            } catch (Exception e) {
                log.warn("Echec d'envoi du courriel de reinitialisation : {}", e.getClass().getSimpleName());
            }
        }
        if (props.security().logResetLinks()) {
            log.info("[DEV] Lien de reinitialisation : {}", link);
        } else {
            log.warn("Aucun SMTP configure : le lien de reinitialisation n'a pas pu etre envoye.");
        }
    }
}
