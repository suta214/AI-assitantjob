package com.jobagent.mail;

import java.util.List;

public record OutgoingMail(String to, String subject, String body, List<Attachment> attachments, String threadId) {
    public record Attachment(String filename, String mimeType, byte[] content) {}
}
