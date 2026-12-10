package com.jobagent.job;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobagent.common.ApiException;
import com.jobagent.common.ErrorCode;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lit la page publique d'une offre a partir de son lien, pour pre-remplir l'import manuel.
 *
 * <p>Ordre d'extraction : donnees structurees schema.org {@code JobPosting} (JSON-LD, publiees par la plupart
 * des sites d'emploi et pages carrieres), puis balises Open Graph / titre / texte principal de la page.
 * Le resultat est une proposition a relire : rien n'est invente, un champ introuvable reste vide.</p>
 *
 * <p>Securite (SSRF) : http(s) uniquement, ports 80/443, aucune adresse privee, locale ou de metadonnees,
 * verification a chaque redirection, taille et delais bornes. Les sites dont les conditions d'utilisation
 * interdisent la lecture automatisee sont refuses avec un message explicite.</p>
 */
@Component
public class OfferPageReader {
    private static final Logger log = LoggerFactory.getLogger(OfferPageReader.class);
    private static final int MAX_BYTES = 3 * 1024 * 1024;
    private static final int MAX_REDIRECTS = 5;
    private static final int MAX_DESCRIPTION = 60_000;

    /** Domaines dont les conditions d'utilisation interdisent l'extraction automatisee. */
    private static final Set<String> FORBIDDEN_DOMAINS = Set.of("linkedin.com", "indeed.com", "glassdoor.com");
    private static final Set<String> FORBIDDEN_PREFIXES = Set.of("indeed.", "glassdoor.");

    public record OfferPreview(String url, String title, String company, String location, String country,
                               String description, ContractType contractType, RemoteType remoteType,
                               String method, List<String> warnings) {}

    private final ObjectMapper json;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public OfferPageReader(ObjectMapper json) {
        this.json = json;
    }

    public OfferPreview read(String url) {
        URI uri = checkedUri(url);
        String html = fetch(uri);
        return parse(uri.toString(), html);
    }

    /** Texte public d une page et liens absolus qu elle contient, pour l extraction par IA d une source officielle. */
    public record PageContent(String url, String text, java.util.Set<String> links) {}

    public PageContent readListing(String url) {
        URI uri = checkedUri(url);
        Document doc = Jsoup.parse(fetch(uri), uri.toString());
        java.util.Set<String> links = new java.util.LinkedHashSet<>();
        for (Element a : doc.select("a[href]")) {
            String abs = a.absUrl("href");
            if (!abs.startsWith("http")) continue;
            String label = a.text().trim();
            links.add(abs);
            if (!label.isEmpty() && links.size() <= 400) a.appendText(" <" + abs + ">");
        }
        return new PageContent(uri.toString(), pageText(doc), links);
    }

    // ---------------------------------------------------------------- recuperation securisee

    static URI checkedUri(String url) {
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.VALIDATION, "Lien de l'offre invalide.");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https") || uri.getHost() == null) {
            throw new ApiException(ErrorCode.VALIDATION, "Le lien doit commencer par http:// ou https://.");
        }
        if (uri.getPort() != -1 && uri.getPort() != 80 && uri.getPort() != 443) {
            throw new ApiException(ErrorCode.VALIDATION, "Ce lien utilise un port non autorisé.");
        }
        if (uri.getUserInfo() != null) {
            throw new ApiException(ErrorCode.VALIDATION, "Lien de l'offre invalide.");
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (isForbiddenSite(host)) {
            throw new ApiException(ErrorCode.BUSINESS_RULE, siteName(host)
                    + " n'autorise pas la lecture automatique de ses pages. Copiez l'intitulé et le texte de l'annonce"
                    + " dans le formulaire : l'offre sera analysée de la même façon.");
        }
        return uri;
    }

    static boolean isForbiddenSite(String host) {
        for (String d : FORBIDDEN_DOMAINS) if (host.equals(d) || host.endsWith("." + d)) return true;
        String bare = host.startsWith("www.") ? host.substring(4) : host;
        for (String p : FORBIDDEN_PREFIXES) if (bare.startsWith(p) || bare.contains("." + p)) return true;
        return false;
    }

    private static String siteName(String host) {
        if (host.contains("linkedin")) return "LinkedIn";
        if (host.contains("indeed")) return "Indeed";
        if (host.contains("glassdoor")) return "Glassdoor";
        return "Ce site";
    }

    /** Refuse les adresses non publiques (boucle locale, reseau prive, lien local, metadonnees cloud...). */
    static void checkPublicHost(String host) {
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            throw new ApiException(ErrorCode.BUSINESS_RULE, "Ce site est introuvable. Vérifiez le lien.");
        }
        for (InetAddress a : addresses) {
            if (!isPublic(a)) throw new ApiException(ErrorCode.VALIDATION, "Ce lien ne pointe pas vers un site public.");
        }
    }

    static boolean isPublic(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress()
                || a.isMulticastAddress()) return false;
        byte[] b = a.getAddress();
        if (a instanceof Inet4Address) {
            int b0 = b[0] & 0xff, b1 = b[1] & 0xff;
            if (b0 == 0 || b0 >= 240) return false;              // 0.0.0.0/8, reserve
            if (b0 == 100 && b1 >= 64 && b1 <= 127) return false; // 100.64.0.0/10 (CGNAT)
            if (b0 == 192 && b1 == 0 && (b[2] & 0xff) == 0) return false;
            if (b0 == 198 && (b1 == 18 || b1 == 19)) return false;
        } else if (a instanceof Inet6Address) {
            if ((b[0] & 0xfe) == 0xfc) return false;              // fc00::/7 (adresses uniques locales)
            boolean v4mapped = true;
            for (int i = 0; i < 10; i++) if (b[i] != 0) v4mapped = false;
            if (v4mapped && (b[10] & 0xff) == 0xff && (b[11] & 0xff) == 0xff) {
                try {
                    return isPublic(InetAddress.getByAddress(new byte[] {b[12], b[13], b[14], b[15]}));
                } catch (UnknownHostException e) {
                    return false;
                }
            }
        }
        return true;
    }

    private String fetch(URI start) {
        URI uri = start;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            checkedUri(uri.toString());
            checkPublicHost(uri.getHost());
            HttpRequest req = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "fr,en;q=0.8")
                    .header("User-Agent", "Mozilla/5.0 (compatible; OpportunityAI/1.0; job offer import on user request)")
                    .GET().build();
            HttpResponse<InputStream> res;
            try {
                res = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
            } catch (IOException e) {
                throw new ApiException(ErrorCode.BUSINESS_RULE, "Impossible de joindre ce site. Réessayez ou copiez le texte de l'annonce.");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ApiException(ErrorCode.BUSINESS_RULE, "Lecture de la page interrompue.");
            }
            int status = res.statusCode();
            if (status >= 300 && status < 400) {
                closeQuietly(res.body());
                String location = res.headers().firstValue("Location").orElse(null);
                if (location == null) break;
                uri = uri.resolve(location);
                continue;
            }
            try (InputStream in = res.body()) {
                if (status == 401 || status == 403 || status == 429) {
                    throw new ApiException(ErrorCode.BUSINESS_RULE, "Ce site refuse la lecture automatique de la page (code "
                            + status + "). Copiez le texte de l'annonce dans le formulaire.");
                }
                if (status == 404 || status == 410) {
                    throw new ApiException(ErrorCode.BUSINESS_RULE, "Cette annonce n'existe plus ou le lien est incorrect.");
                }
                if (status >= 400) {
                    throw new ApiException(ErrorCode.BUSINESS_RULE, "Le site a répondu par une erreur (code " + status + ").");
                }
                String type = res.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT);
                if (!type.isEmpty() && !type.contains("html")) {
                    throw new ApiException(ErrorCode.BUSINESS_RULE, "Ce lien ne mène pas à une page web d'annonce.");
                }
                byte[] body = in.readNBytes(MAX_BYTES);
                return new String(body, StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new ApiException(ErrorCode.BUSINESS_RULE, "Lecture de la page impossible.");
            }
        }
        throw new ApiException(ErrorCode.BUSINESS_RULE, "Trop de redirections pour ce lien.");
    }

    private static void closeQuietly(InputStream in) {
        try {
            in.close();
        } catch (IOException ignored) {
            // rien a faire
        }
    }

    // ---------------------------------------------------------------- extraction

    OfferPreview parse(String url, String html) {
        Document doc = Jsoup.parse(html, url);
        List<String> warnings = new ArrayList<>();
        JsonNode posting = findJobPosting(doc);
        if (posting != null) {
            String title = text(posting.path("title"));
            String company = text(posting.path("hiringOrganization").path("name"));
            if (company == null) company = text(posting.path("hiringOrganization"));
            JsonNode loc = first(posting.path("jobLocation"));
            JsonNode addr = loc.path("address");
            String city = text(addr.path("addressLocality"));
            String region = text(addr.path("addressRegion"));
            String country = countryCode(addr.path("addressCountry").isObject()
                    ? text(addr.path("addressCountry").path("name")) : text(addr.path("addressCountry")));
            String location = city != null ? city : region;
            String rawDescription = text(posting.path("description"));
            String description = rawDescription == null ? null
                    : OfferNormalizer.plainText(org.jsoup.parser.Parser.unescapeEntities(rawDescription, false));
            RemoteType remote = "TELECOMMUTE".equalsIgnoreCase(text(posting.path("jobLocationType"))) ? RemoteType.REMOTE : null;
            ContractType contract = contractType(posting.path("employmentType"));
            if (description == null || description.isBlank()) {
                description = pageText(doc);
                warnings.add("Description reprise du texte de la page : à relire.");
            }
            if (country == null) warnings.add("Pays non indiqué par la page : choisissez-le.");
            return new OfferPreview(url, title, company, location, country, truncate(description), contract, remote,
                    "JOB_POSTING", warnings);
        }
        // Repli : metadonnees et texte principal.
        String title = firstNonBlank(meta(doc, "og:title"), doc.title(), textOf(doc.selectFirst("h1")));
        String company = meta(doc, "og:site_name");
        String description = pageText(doc);
        warnings.add("La page ne publie pas de données structurées : intitulé et description repris du texte de la page,"
                + " entreprise, lieu et pays à vérifier.");
        return new OfferPreview(url, title, company, null, null, truncate(description), null, null, "PAGE_TEXT", warnings);
    }

    private JsonNode findJobPosting(Document doc) {
        for (Element script : doc.select("script[type=application/ld+json]")) {
            try {
                JsonNode found = searchPosting(json.readTree(script.data()), 0);
                if (found != null) return found;
            } catch (IOException e) {
                log.debug("JSON-LD illisible ignore");
            }
        }
        return null;
    }

    private static JsonNode searchPosting(JsonNode n, int depth) {
        if (n == null || depth > 6) return null;
        if (n.isArray()) {
            for (JsonNode c : n) {
                JsonNode f = searchPosting(c, depth + 1);
                if (f != null) return f;
            }
            return null;
        }
        if (!n.isObject()) return null;
        JsonNode type = n.path("@type");
        if (type.isTextual() && type.asText().equalsIgnoreCase("JobPosting")) return n;
        if (type.isArray()) for (JsonNode t : type) if (t.asText().equalsIgnoreCase("JobPosting")) return n;
        return searchPosting(n.path("@graph"), depth + 1);
    }

    private static JsonNode first(JsonNode n) {
        return n.isArray() && !n.isEmpty() ? n.get(0) : n;
    }

    private static String text(JsonNode n) {
        if (n == null || n.isMissingNode() || n.isNull()) return null;
        if (n.isArray()) return n.isEmpty() ? null : text(n.get(0));
        if (n.isObject()) return null;
        String s = n.asText().trim();
        return s.isEmpty() ? null : s;
    }

    static ContractType contractType(JsonNode n) {
        List<String> values = new ArrayList<>();
        if (n.isArray()) n.forEach(v -> values.add(v.asText()));
        else if (n.isTextual()) values.add(n.asText());
        for (String v : values) {
            String s = v.toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
            if (s.contains("INTERN")) return ContractType.INTERNSHIP;
            if (s.contains("CONTRACTOR")) return ContractType.FREELANCE;
            // TEMPORARY n'est pas repris : des sites l'emploient aussi pour des postes permanents.
        }
        return null;
    }

    /** Code ISO alpha-2 depuis un code (MA, MAR) ou un nom de pays en francais ou en anglais. */
    static String countryCode(String value) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim();
        if (v.length() == 2 && Set.of(Locale.getISOCountries()).contains(v.toUpperCase(Locale.ROOT))) {
            return v.toUpperCase(Locale.ROOT);
        }
        String folded = fold(v);
        for (String code : Locale.getISOCountries()) {
            Locale l = Locale.of("", code);
            try {
                if (l.getISO3Country().equalsIgnoreCase(v)) return code;
            } catch (java.util.MissingResourceException ignored) {
                // pas de code alpha-3
            }
            if (fold(l.getDisplayCountry(Locale.ENGLISH)).equals(folded) || fold(l.getDisplayCountry(Locale.FRENCH)).equals(folded)) {
                return code;
            }
        }
        return null;
    }

    private static String fold(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }

    private static String meta(Document doc, String property) {
        Element e = doc.selectFirst("meta[property=" + property + "], meta[name=" + property + "]");
        String v = e == null ? null : e.attr("content").trim();
        return v == null || v.isEmpty() ? null : v;
    }

    private static String textOf(Element e) {
        return e == null ? null : e.text().trim();
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) if (v != null && !v.isBlank()) return v.trim();
        return null;
    }

    private static String pageText(Document doc) {
        doc.select("script, style, noscript, nav, header, footer, form, svg, iframe").remove();
        Element main = doc.selectFirst("main, article, [role=main]");
        String t = (main != null ? main : doc.body()) == null ? "" : (main != null ? main : doc.body()).wholeText();
        return t.replaceAll("[ \\t\\x0B\\f\\r]+", " ").replaceAll("\\n\\s*\\n\\s*\\n+", "\n\n").trim();
    }

    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() > MAX_DESCRIPTION ? s.substring(0, MAX_DESCRIPTION) : s;
    }
}
