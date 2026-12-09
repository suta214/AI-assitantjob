package com.jobagent.mail;

import java.util.List;
import java.util.UUID;

/** Canal d'envoi et de lecture. Le modele IA n'a jamais acces a cette interface. */
public interface MailGateway {
    String mode();

    boolean canSend(UUID userId);

    SendResult send(UUID userId, OutgoingMail mail);

    /** Messages recus dans un fil de discussion (lecture autorisee uniquement). */
    List<InboundMessage> readThread(UUID userId, String threadId);
}
