package com.jobagent.job.connector;

import com.jobagent.job.Source;
import com.jobagent.job.SourceType;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Flux RSS 2.0 / Atom generique (alertes emploi autorisees ajoutees par l'administrateur). */
@Component
public class RssConnector implements JobConnector {
    private final HttpFetcher http;

    public RssConnector(HttpFetcher http) { this.http = http; }

    @Override
    public boolean supports(Source s) {
        return s.getType() == SourceType.RSS;
    }

    @Override
    public List<RawJob> fetch(Source source, SearchQuery query) throws Exception {
        var doc = Jsoup.parse(http.get(source.getBaseUrl(), "application/rss+xml, application/atom+xml, application/xml"),
                "", Parser.xmlParser());
        List<RawJob> out = new ArrayList<>();
        for (Element item : doc.select("item, entry")) {
            if (out.size() >= query.maxResults()) break;
            String link = item.selectFirst("link") == null ? "" : item.selectFirst("link").hasAttr("href")
                    ? item.selectFirst("link").attr("href") : item.selectFirst("link").text();
            String guid = text(item, "guid, id");
            String desc = text(item, "description, summary, content");
            out.add(new RawJob(guid.isBlank() ? link : guid, link, text(item, "title"), null, null, desc, null, null,
                    date(text(item, "pubDate, published, updated")), null));
        }
        return out;
    }

    private static String text(Element e, String css) {
        Element f = e.selectFirst(css);
        return f == null ? "" : f.text();
    }

    private static Instant date(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return ZonedDateTime.parse(s, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
        } catch (Exception e) {
            try {
                return Instant.parse(s);
            } catch (Exception ignored) {
                return null;
            }
        }
    }
}
