package com.jobagent.mail;

import jakarta.activation.DataHandler;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.*;
import jakarta.mail.util.ByteArrayDataSource;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

public final class MimeBuilder {
    private MimeBuilder() {}

    public static byte[] build(String from, OutgoingMail mail) throws Exception {
        MimeMessage msg = new MimeMessage(Session.getInstance(new Properties()));
        if (from != null) msg.setFrom(new InternetAddress(from));
        msg.setRecipient(Message.RecipientType.TO, new InternetAddress(mail.to(), true));
        msg.setSubject(mail.subject(), StandardCharsets.UTF_8.name());
        MimeMultipart multipart = new MimeMultipart();
        MimeBodyPart text = new MimeBodyPart();
        text.setText(mail.body(), StandardCharsets.UTF_8.name());
        multipart.addBodyPart(text);
        for (OutgoingMail.Attachment a : mail.attachments()) {
            MimeBodyPart part = new MimeBodyPart();
            part.setDataHandler(new DataHandler(new ByteArrayDataSource(a.content(), a.mimeType())));
            part.setFileName(MimeUtility.encodeText(a.filename(), StandardCharsets.UTF_8.name(), "B"));
            multipart.addBodyPart(part);
        }
        msg.setContent(multipart);
        msg.saveChanges();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        msg.writeTo(out);
        return out.toByteArray();
    }
}
