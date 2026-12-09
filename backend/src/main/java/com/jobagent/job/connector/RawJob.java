package com.jobagent.job.connector;

import java.time.Instant;

/** Offre brute renvoyee par un connecteur, avant normalisation. */
public record RawJob(String externalId, String url, String title, String company, String location,
                     String descriptionHtml, Boolean remote, String contractHint, Instant publishedAt,
                     Instant expiresAt) {}
