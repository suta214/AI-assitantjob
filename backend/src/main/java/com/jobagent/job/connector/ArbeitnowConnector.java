package com.jobagent.job.connector;

import com.fasterxml.jackson.databind.JsonNode;
import com.jobagent.common.Json;
import com.jobagent.job.Source;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** API publique Arbeitnow (https://www.arbeitnow.com/api/job-board-api), paginee, sans cle. */
@Component
public class ArbeitnowConnector implements JobConnector {
    private static final int MAX_PAGES = 3;
    private final HttpFetcher http;

    public ArbeitnowConnector(HttpFetcher http) { this.http = http; }

    @Override
    public boolean supports(Source s) {
        return s.getBaseUrl() != null && s.getBaseUrl().contains("arbeitnow.com");
    }

    @Override
    public List<RawJob> fetch(Source source, SearchQuery query) throws Exception {
        List<RawJob> out = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES && out.size() < query.maxResults(); page++) {
            JsonNode root = Json.MAPPER.readTree(http.get(source.getBaseUrl() + "?page=" + page, "application/json"));
            JsonNode data = root.path("data");
            if (!data.isArray() || data.isEmpty()) break;
            for (JsonNode j : data) {
                List<String> types = new ArrayList<>();
                j.path("job_types").forEach(t -> types.add(t.asText()));
                long created = j.path("created_at").asLong(0);
                out.add(new RawJob(j.path("slug").asText(), j.path("url").asText(), j.path("title").asText(),
                        j.path("company_name").asText(null), j.path("location").asText(null),
                        j.path("description").asText(""), j.path("remote").asBoolean(false), String.join(" ", types),
                        created > 0 ? Instant.ofEpochSecond(created) : null, null));
            }
            if (root.path("links").path("next").isNull()) break;
        }
        return out;
    }
}
