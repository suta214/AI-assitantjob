package com.jobagent.application;

import com.jobagent.common.Text;
import com.jobagent.mail.InboundMessage;
import com.jobagent.mail.MailGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Lecture automatique des reponses (Gmail, lecture autorisee par l'utilisatrice) dans les fils des candidatures envoyees.
 * Seul l'extrait du message est conserve. Le classement est suggere ; le statut change apres confirmation.
 */
@Component
public class ReplyPoller {
    private static final Logger log = LoggerFactory.getLogger(ReplyPoller.class);
    private static final EnumSet<ApplicationStatus> WATCHED = EnumSet.of(ApplicationStatus.SENT, ApplicationStatus.REPLIED,
            ApplicationStatus.INTERVIEW);

    private final ApplicationRepository apps;
    private final MessageRepository messages;
    private final MailGateway mail;
    private final ApplicationService applications;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public ReplyPoller(ApplicationRepository apps, MessageRepository messages, MailGateway mail, ApplicationService applications,
                       JdbcTemplate jdbc, TransactionTemplate tx) {
        this.apps = apps;
        this.messages = messages;
        this.mail = mail;
        this.applications = applications;
        this.jdbc = jdbc;
        this.tx = tx;
    }

    @Scheduled(initialDelayString = "${jobagent.replies.initial-delay-ms:180000}", fixedDelayString = "${jobagent.replies.interval-ms:1800000}")
    public void tick() {
        if (!"GMAIL".equalsIgnoreCase(mail.mode())) return;
        for (Application a : apps.findByStatusInAndThreadIdNotNull(WATCHED)) {
            try {
                List<InboundMessage> in = mail.readThread(a.getUserId(), a.getThreadId());
                if (!in.isEmpty()) tx.executeWithoutResult(s -> ingest(a.getId(), a.getUserId(), in));
            } catch (Exception e) {
                log.debug("Lecture des reponses du dossier {} impossible : {}", a.getId(), e.toString());
            }
        }
    }

    /** Enregistre les messages nouveaux d'un fil ; retourne le nombre ajoute. */
    int ingest(UUID applicationId, UUID userId, List<InboundMessage> inbound) {
        Application a = applications.owned(userId, applicationId);
        int added = 0;
        for (InboundMessage m : inbound) {
            if (m.externalId() == null || messages.existsByApplicationIdAndExternalId(a.getId(), m.externalId())) continue;
            Instant at = m.receivedAt() == null ? Instant.now() : m.receivedAt();
            Message msg = new Message(a.getId(), userId, Message.Direction.INBOUND, "GMAIL", Text.truncate(m.subject(), 500),
                    Text.truncate(m.snippet(), 2000), at);
            msg.setExternalId(Text.truncate(m.externalId(), 200));
            Message.Classification c = MessageClassifier.suggest(m.subject(), m.snippet());
            msg.setSuggestedClassification(c);
            messages.save(msg);
            if (a.getLastMessageAt() == null || at.isAfter(a.getLastMessageAt())) a.setLastMessageAt(at);
            applications.record(a, "APPLICATION_MESSAGE_RECEIVED", a.getStatus(), a.getStatus(), Text.truncate(m.subject(), 200));
            jdbc.update("INSERT INTO app.notifications (id, user_id, type, title, body, link, is_read, created_at) VALUES (?,?,?,?,?,?,FALSE,?)",
                    UUID.randomUUID(), userId, c == Message.Classification.INTERVIEW ? "INTERVIEW" : "INFO",
                    Text.truncate("Nouvelle réponse : " + label(c), 200),
                    Text.truncate("« " + orNone(m.subject()) + " » — confirmez le type de réponse dans le dossier.", 1000),
                    "/applications/" + a.getId(), Timestamp.from(Instant.now()));
            added++;
        }
        return added;
    }

    private static String orNone(String s) { return s == null || s.isBlank() ? "(sans objet)" : s; }

    private static String label(Message.Classification c) {
        return switch (c) {
            case REJECTION -> "refus probable";
            case INTERVIEW -> "invitation à un entretien";
            case INFO_REQUEST -> "demande d'informations";
            case ACKNOWLEDGEMENT -> "accusé de réception";
            case OTHER -> "à lire";
        };
    }
}
