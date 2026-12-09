package com.jobagent.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.UUID;

/** Mode test : aucun courriel ne part. L'envoi est simule et journalise sans contenu. */
public class DryRunMailGateway implements MailGateway {
    private static final Logger log = LoggerFactory.getLogger(DryRunMailGateway.class);

    @Override public String mode() { return "DRY_RUN"; }

    @Override public boolean canSend(UUID userId) { return true; }

    @Override
    public SendResult send(UUID userId, OutgoingMail mail) {
        log.info("[DRY_RUN] Envoi simule ({} piece(s) jointe(s)).", mail.attachments().size());
        String id = "dryrun-" + UUID.randomUUID();
        return SendResult.sent(id, mail.threadId() != null ? mail.threadId() : id);
    }

    @Override
    public List<InboundMessage> readThread(UUID userId, String threadId) {
        return List.of();
    }
}
