package com.jobagent.document;

import com.jobagent.common.Text;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyse heuristique d'un CV (sans IA, aucune donnee transmise a l'exterieur).
 * Repere les sections, puis propose identite, formations et experiences.
 * Tout resultat reste une proposition a verifier par la personne.
 */
public final class CvParser {
    public record Parsed(String fullName, String headline, String linkedin,
                         List<CvExtraction.Edu> education, List<CvExtraction.Exp> experiences) {}

    private enum Section { NONE, EXPERIENCE, EDUCATION, OTHER }

    private static final Pattern H_EXPERIENCE = Pattern.compile(
            "^(experiences?( professionnelles?)?|parcours professionnel|work experience|professional experience|experience professionnelle|employment( history)?|berufserfahrung|berufliche erfahrung|stages?( et experiences?)?|internships?)$");
    private static final Pattern H_EDUCATION = Pattern.compile(
            "^(formations?( academiques?)?|education|diplomes?|etudes|parcours academique|cursus( academique)?|academic background|ausbildung|bildungsweg|studium|diplomes et formations?|formation et diplomes?)$");
    private static final Pattern H_OTHER = Pattern.compile(
            "^(competences?( techniques)?|skills|technical skills|kenntnisse|langues?|languages?|sprachen|projets?( academiques| personnels)?|projects?|certifications?|certificats?|centres? d.interets?|loisirs|interests|hobbies|references|profil|profile|summary|resume|a propos|about me|contact|coordonnees|informations personnelles|qualites|soft skills|activites( associatives| extra.?professionnelles)?)$");

    private static final String MONTH = "(?:jan|janv|janvier|january|januar|feb|fev|fevr|fevrier|february|februar|mar|mars|march|marz|apr|avr|avril|april|may|mai|jun|juin|june|juni|jul|juil|juillet|july|juli|aug|aou|aout|august|sep|sept|septembre|september|oct|octobre|october|oktober|nov|novembre|november|dec|decembre|december|dezember)\\.?";
    private static final String DATE = "(?:(" + MONTH + ")\\s+|(\\d{1,2})[/.-])?((?:19|20)\\d{2})";
    private static final Pattern RANGE = Pattern.compile(DATE + "\\s*(?:-|–|—|a|au|to|bis|>)\\s*(?:" + DATE
            + "|(present|aujourd.hui|actuel(?:lement)?|now|current|heute|en cours|ce jour))");
    private static final Pattern YEAR = Pattern.compile("\\b((?:19|20)\\d{2})\\b");
    private static final Pattern DEGREE = Pattern.compile(
            "\\b(master|mastere|msc|m\\.sc|bsc\\b|b\\.sc|ba\\b|beng\\b|meng\\b|mba|bachelor|licence|license|doctorat|phd|ph\\.d|dut|bts|deug|deust|diplome|ingenieur|cycle ingenieur|classes? preparatoires?|baccalaureat|bac\\b|technicien|abitur|ausbildung|certificat)");
    private static final Pattern SCHOOL = Pattern.compile(
            "(universit|ecole|institut|faculte|lycee|school|college|hochschule|academy|academie|ensa|ensias|emsi|enset|est |encg|iscae|ofppt|isga|inpt|ehtp|emi\\b|fst\\b|fsjes)");
    private static final Pattern LINKEDIN = Pattern.compile("(?:https?://)?(?:[a-z]{2,3}\\.)?linkedin\\.com/in/[A-Za-z0-9_%-]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern NAME = Pattern.compile("^[\\p{L}][\\p{L}'’-]+(?:\\s+[\\p{L}][\\p{L}'’.-]*){1,3}$");
    private static final Map<String, Integer> MONTHS = new HashMap<>();

    static {
        String[][] m = {
                {"jan", "1"}, {"fev", "2"}, {"feb", "2"}, {"mar", "3"}, {"avr", "4"}, {"apr", "4"}, {"mai", "5"}, {"may", "5"},
                {"juin", "6"}, {"jun", "6"}, {"juil", "7"}, {"jul", "7"}, {"aou", "8"}, {"aug", "8"}, {"sep", "9"},
                {"oct", "10"}, {"okt", "10"}, {"nov", "11"}, {"dec", "12"}, {"dez", "12"}};
        for (String[] e : m) MONTHS.put(e[0], Integer.parseInt(e[1]));
    }

    private CvParser() {}

    public static Parsed parse(String raw) {
        String text = raw == null ? "" : raw.length() > 60_000 ? raw.substring(0, 60_000) : raw;
        List<String> lines = new ArrayList<>();
        for (String l : text.split("\\R")) {
            String t = l.replace('\u00a0', ' ').replaceAll("[\\t ]+", " ").replaceAll("^[•●▪■◦·*\\-–]\\s*", "").strip();
            if (!t.isEmpty()) lines.add(t);
        }

        // Decoupage en sections
        Map<Section, List<String>> sections = new EnumMap<>(Section.class);
        for (Section s : Section.values()) sections.put(s, new ArrayList<>());
        Section current = Section.NONE;
        for (String l : lines) {
            Section h = header(l);
            if (h != null) {
                current = h;
                continue;
            }
            sections.get(current).add(l);
        }

        String linkedin = null;
        Matcher lm = LINKEDIN.matcher(text);
        if (lm.find()) linkedin = lm.group();

        String[] identity = identity(lines);
        List<CvExtraction.Exp> exps = experiences(sections.get(Section.EXPERIENCE));
        List<CvExtraction.Edu> edu = education(sections.get(Section.EDUCATION).isEmpty() ? lines : sections.get(Section.EDUCATION));
        return new Parsed(identity[0], identity[1], linkedin, edu, exps);
    }

    static Section header(String line) {
        if (line.length() > 45) return null;
        String f = Text.fold(line).replaceAll("[^a-z' ]", " ").replaceAll("\\s+", " ").strip();
        if (f.isEmpty()) return null;
        if (H_EXPERIENCE.matcher(f).matches()) return Section.EXPERIENCE;
        if (H_EDUCATION.matcher(f).matches()) return Section.EDUCATION;
        if (H_OTHER.matcher(f).matches()) return Section.OTHER;
        return null;
    }

    /** Nom : premiere ligne courte composee de 2 a 4 mots alphabetiques ; titre : ligne suivante courte. */
    private static String[] identity(List<String> lines) {
        for (int i = 0; i < Math.min(8, lines.size()); i++) {
            String l = lines.get(i);
            if (l.length() <= 50 && !l.contains("@") && !l.matches(".*\\d.*") && header(l) == null && NAME.matcher(l).matches()) {
                String headline = null;
                if (i + 1 < lines.size()) {
                    String n = lines.get(i + 1);
                    if (n.length() <= 90 && !n.contains("@") && !n.matches(".*\\d{4,}.*") && header(n) == null) headline = n;
                }
                return new String[]{titleCase(l), headline};
            }
        }
        return new String[]{null, null};
    }

    private static String titleCase(String s) {
        if (!s.equals(s.toUpperCase(Locale.ROOT))) return s;
        StringBuilder b = new StringBuilder();
        for (String w : s.toLowerCase(Locale.ROOT).split(" ")) {
            if (b.length() > 0) b.append(' ');
            b.append(w.isEmpty() ? w : Character.toUpperCase(w.charAt(0)) + w.substring(1));
        }
        return b.toString();
    }

    static List<CvExtraction.Exp> experiences(List<String> lines) {
        List<CvExtraction.Exp> out = new ArrayList<>();
        Set<Integer> used = new HashSet<>();
        for (int i = 0; i < lines.size() && out.size() < 15; i++) {
            String folded = Text.fold(lines.get(i));
            Matcher m = RANGE.matcher(folded);
            if (!m.find()) continue;
            String start = month(m.group(1), m.group(2), m.group(3));
            String end = m.group(7) != null ? null : month(m.group(4), m.group(5), m.group(6));
            String rest = clean(cut(lines.get(i), m.start(), m.end()));
            used.add(i);
            String heading = rest;
            if (heading.length() < 3 && i > 0 && !used.contains(i - 1) && !RANGE.matcher(Text.fold(lines.get(i - 1))).find()) {
                heading = lines.get(i - 1);
                used.add(i - 1);
            }
            int next = i + 1;
            if (heading.length() < 3 && next < lines.size()) {
                heading = lines.get(next);
                used.add(next++);
            }
            String[] tc = splitTitleCompany(heading);
            String company = tc[1];
            if (company.isEmpty() && next < lines.size() && lines.get(next).length() <= 80
                    && !RANGE.matcher(Text.fold(lines.get(next))).find()) {
                company = lines.get(next);
                used.add(next++);
            }
            StringBuilder desc = new StringBuilder();
            for (int j = next; j < lines.size() && desc.length() < 600; j++) {
                if (RANGE.matcher(Text.fold(lines.get(j))).find()) break;
                // La ligne precedant une plage de dates est souvent le titre de l'entree suivante.
                if (j + 1 < lines.size() && isBareRange(lines.get(j + 1))) break;
                if (desc.length() > 0) desc.append('\n');
                desc.append(lines.get(j));
            }
            out.add(new CvExtraction.Exp(trim(tc[0], 200), trim(company, 200), "", start, end, trim(desc.toString(), 1000)));
        }
        return out;
    }

    static List<CvExtraction.Edu> education(List<String> lines) {
        List<CvExtraction.Edu> out = new ArrayList<>();
        for (int i = 0; i < lines.size() && out.size() < 8; i++) {
            String l = lines.get(i);
            String f = Text.fold(l);
            if (l.length() > 160 || !DEGREE.matcher(f).find()) continue;
            Integer year = lastYear(f);
            String school = "";
            if (SCHOOL.matcher(f).find() && (l.contains(" - ") || l.contains(",") || l.contains(" | "))) {
                String[] parts = l.split("\\s+[-–|]\\s+|,\\s*", 2);
                l = parts[0];
                school = parts.length > 1 ? parts[1] : "";
            }
            for (int j = i + 1; j < Math.min(lines.size(), i + 3) && (school.isEmpty() || year == null); j++) {
                String nf = Text.fold(lines.get(j));
                if (DEGREE.matcher(nf).find() && !SCHOOL.matcher(nf).find()) break;
                if (school.isEmpty() && SCHOOL.matcher(nf).find()) school = lines.get(j);
                if (year == null) year = lastYear(nf);
            }
            if (year == null && i > 0) year = lastYear(Text.fold(lines.get(i - 1)));
            String degree = clean(l.replaceAll("\\b(?:19|20)\\d{2}\\b", ""));
            school = clean(school.replaceAll("\\b(?:19|20)\\d{2}\\b", ""));
            if (degree.length() < 3) continue;
            String[] df = splitField(degree);
            out.add(new CvExtraction.Edu(trim(df[0], 200), trim(school, 200), trim(df[1], 200), year));
        }
        return out;
    }

    private static boolean isBareRange(String line) {
        Matcher m = RANGE.matcher(Text.fold(line));
        return m.find() && clean(cut(line, m.start(), m.end())).length() < 3;
    }

    private static String[] splitTitleCompany(String s) {
        for (String sep : new String[]{" chez ", " at ", " @ ", " bei ", " – ", " — ", " - ", " | ", ", "}) {
            int k = s.indexOf(sep);
            if (k > 1) return new String[]{clean(s.substring(0, k)), clean(s.substring(k + sep.length()))};
        }
        return new String[]{clean(s), ""};
    }

    private static String[] splitField(String degree) {
        Matcher m = Pattern.compile("(?i)\\s+(?:en|in|de|d'|option|specialite|spécialité|parcours)\\s+(.+)$").matcher(degree);
        if (m.find() && m.start() > 2) return new String[]{degree.substring(0, m.start()).strip(), m.group(1).strip()};
        return new String[]{degree, ""};
    }

    private static Integer lastYear(String s) {
        Matcher m = YEAR.matcher(s);
        Integer y = null;
        while (m.find()) y = Integer.parseInt(m.group(1));
        return y;
    }

    private static String month(String monthWord, String monthNum, String year) {
        if (year == null) return null;
        Integer mm = null;
        if (monthNum != null) mm = Integer.parseInt(monthNum);
        else if (monthWord != null) {
            String w = monthWord.replace(".", "");
            for (var e : MONTHS.entrySet()) if (w.startsWith(e.getKey())) { mm = e.getValue(); break; }
        }
        if (mm == null || mm < 1 || mm > 12) mm = 1;
        return year + "-" + (mm < 10 ? "0" : "") + mm;
    }

    /** Retire la plage de dates de la ligne d'origine (indices calcules sur le texte replie, meme longueur). */
    private static String cut(String original, int start, int end) {
        if (end > original.length()) return original;
        return original.substring(0, start) + " " + original.substring(end);
    }

    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("^[\\s,;:|()\\[\\]–—-]+|[\\s,;:|()\\[\\]–—-]+$", "").replaceAll("\\s+", " ").strip();
    }

    private static String trim(String s, int max) {
        return s == null ? "" : s.length() > max ? s.substring(0, max) : s;
    }
}
