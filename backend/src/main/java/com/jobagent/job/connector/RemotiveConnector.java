package com.jobagent.job.connector;

import com.fasterxml.jackson.databind.JsonNode;
import com.jobagent.common.Json;
import com.jobagent.job.Source;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

/** API publique Remotive (offres en teletravail). Un appel par mot-cle, au plus 3 mots-cles par execution. */
@Component
public class RemotiveConnector implements JobConnector {
    private final HttpFetcher http;

    public RemotiveConnector(HttpFetcher http) { this.http = http; }

    @Override
    public boolean supports(Source s) {
        return s.getBaseUrl() != null && s.getBaseUrl().contains("remotive.com");
    }

    @Override
    public List<RawJob> fetch(Source source, SearchQuery query) throws Exception {
        List<String> terms = query.keywords().isEmpty() ? List.of("software") : query.keywords().stream().limit(3).toList();
        Map<String, RawJob> out = new LinkedHashMap<>();
        for (String term : terms) {
            String url = source.getBaseUrl() + "?limit=50&search=" + URLEncoder.encode(term, StandardCharsets.UTF_8);
            JsonNode root = Json.MAPPER.readTree(http.get(url, "application/json"));
            for (JsonNode j : root.path("jobs")) {
                String id = j.path("id").asText();
                out.putIfAbsent(id, new RawJob(id, j.path("url").asText(), j.path("title").asText(),
                        j.path("company_name").asText(null), j.path("candidate_required_location").asText(null),
                        j.path("description").asText(""), true, j.path("job_type").asText(null),
                        parse(j.path("publication_date").asText(null)), null));
            }
        }
        return new ArrayList<>(out.values()).subList(0, Math.min(out.size(), query.maxResults()));
    }

    private static Instant parse(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return LocalDateTime.parse(s).toInstant(ZoneOffset.UTC);
        } catch (Exception e) {
            return null;
        }
    }
}
