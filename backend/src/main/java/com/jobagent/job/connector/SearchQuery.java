package com.jobagent.job.connector;

import java.util.List;

/** Criteres agreges des utilisatrices actives, transmis aux sources qui acceptent une recherche. */
public record SearchQuery(List<String> keywords, int maxResults) {}
