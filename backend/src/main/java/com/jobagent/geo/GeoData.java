package com.jobagent.geo;

import com.jobagent.common.Text;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * Referentiel geographique en memoire : pays du monde (ISO 3166-1) et villes de plus de 5 000 habitants.
 * Source : GeoNames (geonames.org), licence CC BY 4.0 — fichiers generes par database/geo/build-geo.mjs.
 * Aucun appel reseau a l'execution.
 */
@Component
public class GeoData {
    public record Country(String code, String iso3, String nameEn, String capital, String continent, String phone,
                          List<String> languages) {}

    public record City(long id, String name, String country, String region, long population) {}

    private record Indexed(City city, String[] keys) {}

    private final List<Country> countries;
    private final Map<String, Country> byCode = new HashMap<>();
    private volatile Map<String, List<Indexed>> citiesByCountry;

    public GeoData() {
        List<Country> list = new ArrayList<>();
        for (String line : lines("geo/countries.tsv", false)) {
            String[] c = line.split("\t", -1);
            if (c.length < 7) continue;
            Country country = new Country(c[0], c[1], c[2], c[3], c[4], c[5],
                    c[6].isBlank() ? List.of() : List.of(c[6].split(",")));
            list.add(country);
            byCode.put(country.code(), country);
        }
        this.countries = List.copyOf(list);
    }

    public List<Country> countries() { return countries; }

    public Optional<Country> country(String code) {
        return Optional.ofNullable(code == null ? null : byCode.get(code.toUpperCase(Locale.ROOT)));
    }

    /** Recherche par debut de nom (puis contenu), classee par population ; sans texte, les plus grandes villes. */
    public List<City> cities(String country, String query, int limit) {
        List<Indexed> all = index().getOrDefault(country == null ? "" : country.toUpperCase(Locale.ROOT), List.of());
        String q = Text.fold(query == null ? "" : query).strip();
        List<City> prefix = new ArrayList<>(), contains = new ArrayList<>();
        for (Indexed c : all) {
            if (q.isEmpty()) {
                prefix.add(c.city());
            } else {
                int m = match(c.keys(), q);
                if (m == 2) prefix.add(c.city());
                else if (m == 1 && contains.size() < limit) contains.add(c.city());
            }
            if (prefix.size() >= limit) break;
        }
        List<City> out = new ArrayList<>(prefix);
        for (City c : contains) if (out.size() < limit) out.add(c);
        return out;
    }

    private static int match(String[] keys, String q) {
        int best = 0;
        for (String k : keys) {
            if (k.startsWith(q)) return 2;
            if (best == 0 && k.contains(q)) best = 1;
        }
        return best;
    }

    /** Chargement differe : les villes ne sont lues qu'a la premiere recherche. */
    private Map<String, List<Indexed>> index() {
        Map<String, List<Indexed>> m = citiesByCountry;
        if (m != null) return m;
        synchronized (this) {
            if (citiesByCountry == null) {
                Map<String, List<Indexed>> map = new HashMap<>();
                for (String line : lines("geo/cities.tsv.gz", true)) {
                    String[] c = line.split("\t", -1);
                    if (c.length < 7) continue;
                    City city = new City(Long.parseLong(c[0]), c[1], c[3], c[4], Long.parseLong(c[5]));
                    Set<String> keys = new LinkedHashSet<>();
                    keys.add(Text.fold(c[1]));
                    keys.add(Text.fold(c[2]));
                    if (!c[6].isBlank()) for (String a : c[6].split("\\|")) keys.add(Text.fold(a));
                    map.computeIfAbsent(c[3], k -> new ArrayList<>()).add(new Indexed(city, keys.toArray(String[]::new)));
                }
                // Le fichier est deja trie par population decroissante.
                citiesByCountry = map;
            }
            return citiesByCountry;
        }
    }

    private static List<String> lines(String resource, boolean gzip) {
        try (InputStream raw = new ClassPathResource(resource).getInputStream();
             InputStream in = gzip ? new GZIPInputStream(raw) : raw;
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return r.lines().filter(l -> !l.isBlank()).toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Referentiel geographique introuvable : " + resource, e);
        }
    }
}
