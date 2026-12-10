package com.jobagent.job;

import com.jobagent.common.Text;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyse deterministe du texte d'une offre. Le texte est une donnee non fiable : il n'est jamais interprete
 * comme une instruction, seulement recherche par motifs.
 */
public final class OfferAnalyzer {
    private static final List<String> VISA_REFUSED = List.of(
            "no visa sponsorship", "not able to sponsor", "unable to sponsor", "cannot sponsor", "can't sponsor",
            "can not sponsor", "do not sponsor", "does not sponsor", "will not sponsor", "won't sponsor",
            "not offer visa", "not provide visa", "no sponsorship", "without sponsorship", "sponsorship is not available",
            "sponsorship not available", "visa sponsorship is not", "must have the right to work",
            "must already have the right to work", "must be authorized to work", "must be authorised to work",
            "must be eligible to work", "must have a valid work permit", "valid work permit required",
            "eu citizens only", "eu citizenship required", "eu work permit required",
            "pas de sponsoring", "aucun sponsoring", "sans sponsoring", "pas de parrainage", "aucun parrainage",
            "autorisation de travail valide exigee", "keine visa", "kein visum", "keine arbeitserlaubnis",
            "arbeitserlaubnis erforderlich", "gultige arbeitserlaubnis", "kein sponsoring");
    private static final List<String> VISA_CONFIRMED = List.of(
            "visa sponsorship available", "visa sponsorship is available", "visa sponsorship provided",
            "visa sponsorship offered", "offer visa sponsorship", "provide visa sponsorship", "we sponsor",
            "will sponsor", "sponsorship available", "sponsorship is available", "visa support", "visa assistance",
            "help with visa", "help with your visa", "relocation and visa", "visa and relocation",
            "sponsoring de visa", "sponsoring visa", "accompagnement visa", "aide au visa", "visa-unterstutzung",
            "unterstutzung beim visum", "unterstutzung bei visum", "visum unterstutzung", "visumsunterstutzung");

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern YEARS = Pattern.compile(
            "(\\d{1,2})\\s*\\+?\\s*(?:-\\s*\\d{1,2}\\s*)?(?:years?|yrs|ans|annees|jahre|jahren)");
    private static final Set<String> FREE_MAIL = Set.of("gmail.com", "yahoo.com", "hotmail.com", "outlook.com",
            "live.com", "aol.com", "gmx.de", "gmx.net", "web.de", "yahoo.fr", "hotmail.fr", "icloud.com", "proton.me",
            "protonmail.com", "mail.com");

    private static final Map<String, String> COUNTRIES = new LinkedHashMap<>();

    static {
        country("MA", "morocco", "maroc", "marokko", "casablanca", "rabat", "marrakech", "tanger", "tangier", "fes", "agadir");
        country("FR", "france", "frankreich", "paris", "lyon", "marseille", "toulouse", "lille", "bordeaux", "nantes");
        country("DE", "germany", "allemagne", "deutschland", "berlin", "munich", "munchen", "hamburg", "frankfurt",
                "koln", "cologne", "stuttgart", "dusseldorf", "leipzig", "dresden", "hannover", "nurnberg", "bremen");
        country("BE", "belgium", "belgique", "belgien", "brussels", "bruxelles", "antwerp", "gent", "liege");
        country("CH", "switzerland", "suisse", "schweiz", "zurich", "geneve", "geneva", "basel", "lausanne", "bern");
        country("NL", "netherlands", "pays-bas", "niederlande", "amsterdam", "rotterdam", "utrecht", "eindhoven", "the hague");
        country("LU", "luxembourg", "luxemburg");
        country("ES", "spain", "espagne", "spanien", "madrid", "barcelona", "valencia", "malaga");
        country("PT", "portugal", "lisbon", "lisbonne", "porto");
        country("IT", "italy", "italie", "italien", "milan", "rome", "turin");
        country("IE", "ireland", "irlande", "irland", "dublin");
        country("GB", "united kingdom", "royaume-uni", "london", "londres", "manchester", "edinburgh", "uk");
        country("AT", "austria", "autriche", "osterreich", "vienna", "wien", "graz");
        country("CA", "canada", "montreal", "toronto", "vancouver", "quebec", "ottawa");
        country("US", "united states", "etats-unis", "usa", "new york", "san francisco", "seattle", "boston", "austin");
        country("AE", "united arab emirates", "emirats", "uae", "dubai", "abu dhabi");
        country("PL", "poland", "pologne", "polen", "warsaw", "krakow");
        country("SE", "sweden", "suede", "schweden", "stockholm");
        country("DK", "denmark", "danemark", "danemark", "copenhagen");
    }

    private OfferAnalyzer() {}

    private static void country(String code, String... names) {
        for (String n : names) COUNTRIES.put(n, code);
    }

    public static VisaStatus visaStatus(String text) {
        String t = Text.fold(text).replace('’', '\'').replaceAll("\\s+", " ");
        for (String p : VISA_REFUSED) if (t.contains(p)) return VisaStatus.REFUSED;
        for (String p : VISA_CONFIRMED) if (t.contains(p)) return VisaStatus.CONFIRMED;
        return VisaStatus.UNKNOWN;
    }

    public static RemoteType remoteType(String title, String location, String description, Boolean remoteFlag) {
        String t = Text.fold(title + " " + location);
        String d = Text.fold(description);
        if (t.matches(".*\\b(hybrid|hybride)\\b.*") || d.matches("(?s).*\\b(hybrid|hybride|teletravail partiel)\\b.*")) return RemoteType.HYBRID;
        if (Boolean.TRUE.equals(remoteFlag) || t.matches(".*\\b(remote|teletravail|full remote|home ?office|anywhere)\\b.*")
                || d.matches("(?s).*\\b(fully remote|100% remote|full remote|100 % teletravail|remote-first|work from anywhere)\\b.*")) return RemoteType.REMOTE;
        if (d.matches("(?s).*\\b(on-?site|sur site|presentiel|vor ort)\\b.*")) return RemoteType.ONSITE;
        return RemoteType.UNKNOWN;
    }

    public static ContractType contractType(String title, String description, String hint) {
        // Types de poste (formation, stage, freelance) : intitule et indication de la source seulement.
        // La description cite souvent ces mots comme exigence (ex. « Studium/Ausbildung im Bereich Informatik »).
        String head = Text.fold((hint == null ? "" : hint) + " " + title);
        if (head.matches("(?s).*\\bdual(?:es)? studium\\b.*")) return ContractType.DUAL_STUDIUM;
        if (head.matches("(?s).*\\b(ausbildung|azubi)\\b.*")) return ContractType.AUSBILDUNG;
        if (head.matches("(?s).*\\b(graduate program|graduate programme|trainee program|traineeprogramm|young graduate)\\b.*")) return ContractType.GRADUATE;
        if (head.matches("(?s).*\\b(internship|intern|stage|stagiaire|praktikum|werkstudent|working student|pfe)\\b.*")) return ContractType.INTERNSHIP;
        if (head.matches("(?s).*\\b(freelance|freelancer|contractor|independant|freiberuf)\\b.*")) return ContractType.FREELANCE;
        String t = head + " " + Text.fold(description);
        if (t.matches("(?s).*\\b(cdd|fixed[- ]term|befristet|temporary|contrat a duree determinee)\\b.*")) return ContractType.CDD;
        if (t.matches("(?s).*\\b(cdi|permanent|full[- ]time|unbefristet|festanstellung|vollzeit|contrat a duree indeterminee)\\b.*")) return ContractType.CDI;
        return null;
    }

    public static String country(String location, String description) {
        String loc = Text.fold(location);
        for (var e : COUNTRIES.entrySet()) {
            if (loc.matches("(?s).*\\b" + Pattern.quote(e.getKey()) + "\\b.*")) return e.getValue();
        }
        if (location == null || location.isBlank()) {
            String d = Text.fold(description == null ? "" : description.substring(0, Math.min(description.length(), 600)));
            for (var e : COUNTRIES.entrySet()) {
                if (e.getKey().length() > 3 && d.matches("(?s).*\\b" + Pattern.quote(e.getKey()) + "\\b.*")) return e.getValue();
            }
        }
        return null;
    }

    /** Annees d'experience exigees (minimum mentionne a proximite du mot experience), ou implicites selon la seniorite. */
    public static Integer requiredYears(String title, String description) {
        String text = Text.fold(title + "\n" + description);
        Integer min = null;
        Matcher m = YEARS.matcher(text);
        while (m.find()) {
            String window = text.substring(Math.max(0, m.start() - 80), Math.min(text.length(), m.end() + 80));
            if (window.matches("(?s).*(experience|erfahrung|berufserfahrung|xp).*")) {
                int y = Integer.parseInt(m.group(1));
                if (y <= 20 && (min == null || y < min)) min = y;
            }
        }
        if (min != null) return min;
        String t = Text.fold(title);
        if (t.matches(".*\\b(senior|sr\\.?|lead|principal|staff|head of|architect|architecte)\\b.*")) return 5;
        if (t.matches(".*\\b(junior|jr\\.?|graduate|entry|debutant|einsteiger|berufseinsteiger|intern|stage|stagiaire|praktikum|werkstudent|trainee|ausbildung|azubi|alternance|apprenti)\\b.*")) return 0;
        return null;
    }

    public static boolean isJuniorFriendly(String title, String description) {
        String t = Text.fold(title + " " + description);
        return t.matches("(?s).*\\b(junior|graduate|entry[- ]level|debutant|jeune diplome|einsteiger|berufseinsteiger|no experience required|sans experience)\\b.*");
    }

    /** Adresse de candidature mentionnee dans l'offre (premiere adresse non personnelle). */
    public static String recipientEmail(String description) {
        if (description == null) return null;
        Matcher m = EMAIL.matcher(description);
        String fallback = null;
        while (m.find()) {
            String e = m.group().toLowerCase(Locale.ROOT).replaceAll("\\.$", "");
            String domain = e.substring(e.indexOf('@') + 1);
            if (!FREE_MAIL.contains(domain)) return e;
            if (fallback == null) fallback = e;
        }
        return fallback;
    }

    public static boolean isFreeMail(String email) {
        if (email == null || !email.contains("@")) return true;
        return FREE_MAIL.contains(email.substring(email.indexOf('@') + 1).toLowerCase(Locale.ROOT));
    }
}
