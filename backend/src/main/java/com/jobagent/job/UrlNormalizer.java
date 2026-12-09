package com.jobagent.job;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** URL canonique : schema/hote en minuscules, sans fragment, sans parametres de suivi, sans "/" final. */
public final class UrlNormalizer {
    private UrlNormalizer() {}

    public static String canonical(String url) {
        if (url == null || url.isBlank()) throw new IllegalArgumentException("URL manquante");
        try {
            URI u = new URI(url.trim());
            String scheme = u.getScheme() == null ? "https" : u.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) throw new IllegalArgumentException("URL non HTTP");
            String host = u.getHost();
            if (host == null) throw new IllegalArgumentException("URL sans hote");
            host = host.toLowerCase(Locale.ROOT);
            if (host.startsWith("www.")) host = host.substring(4);
            String path = u.getRawPath() == null ? "" : u.getRawPath().replaceAll("/+$", "");
            String query = u.getRawQuery() == null ? null : Arrays.stream(u.getRawQuery().split("&"))
                    .filter(p -> !p.isBlank())
                    .filter(p -> {
                        String k = p.split("=", 2)[0].toLowerCase(Locale.ROOT);
                        return !(k.startsWith("utm_") || k.equals("ref") || k.equals("source") || k.equals("fbclid")
                                || k.equals("gclid") || k.equals("trk") || k.equals("trackingid") || k.equals("refid"));
                    })
                    .sorted()
                    .collect(Collectors.joining("&"));
            return "https://" + host + (u.getPort() > 0 && u.getPort() != 443 && u.getPort() != 80 ? ":" + u.getPort() : "")
                    + path + (query == null || query.isEmpty() ? "" : "?" + query);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("URL invalide");
        }
    }
}
