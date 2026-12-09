package com.jobagent.mail;

import java.time.Instant;

public record InboundMessage(String externalId, String from, String subject, String snippet, Instant receivedAt) {}
