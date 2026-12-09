package com.jobagent.mail;

import java.util.List;
import java.util.UUID;

public class GmailMailGateway implements MailGateway {
    private final GmailClient gmail;
    private final GmailConnectionRepository connections;

    public GmailMailGateway(GmailClient gmail, GmailConnectionRepository connections) {
        this.gmail = gmail;
        this.connections = connections;
    }

    @Override public String mode() { return "GMAIL"; }

    @Override
    public boolean canSend(UUID userId) {
        return gmail.available() && connections.existsById(userId);
    }

    @Override
    public SendResult send(UUID userId, OutgoingMail mail) {
        return gmail.send(userId, mail);
    }

    @Override
    public List<InboundMessage> readThread(UUID userId, String threadId) {
        try {
            return gmail.readThread(userId, threadId);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Lecture interrompue", e);
        } catch (Exception e) {
            throw new IllegalStateException("Lecture Gmail impossible : " + e.getMessage(), e);
        }
    }
}
