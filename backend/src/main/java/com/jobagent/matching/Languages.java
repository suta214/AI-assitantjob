package com.jobagent.matching;

import com.jobagent.common.Text;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Langues, niveaux CECRL et detection des exigences linguistiques dans un texte. */
public final class Languages {
    public record Requirement(String code, String level, boolean required, boolean implied) {}

    public record Mention(String code, String level) {}

    private static final Map<String, String> NAMES_FR = new LinkedHashMap<>();
    private static final Map<String, Pattern> PATTERNS = new LinkedHashMap<>();
    private static final List<String> LEVELS = List.of("A1", "A2", "B1", "B2", "C1", "C2", "NATIVE");
    private static final Pattern CEFR = Pattern.compile("\\b([abc][12])\\b");
    private static final Pattern REQUIRED = Pattern.compile(
            "required|requis|exige|obligatoire|must|mandatory|erforderlich|zwingend|vorausgesetzt|setzen .{0,20}voraus|fluent|fliessend|verhandlungssicher|courant|essential|indispensable");
    private static final Pattern OPTIONAL = Pattern.compile(
            "nice to have|a plus|is a plus|an asset|un atout|un plus|souhaite|apprecie|von vorteil|wunschenswert|wuenschenswert|optional|bonus|preferred|idealement|idealerweise");

    static {
        lang("fr", "Francais", "french", "francais", "franzosisch", "franzoesisch");
        lang("en", "Anglais", "english", "anglais", "englisch");
        lang("de", "Allemand", "german", "allemand", "deutsch", "deutschkenntnisse");
        lang("es", "Espagnol", "spanish", "espagnol", "spanisch", "espanol");
        lang("ar", "Arabe", "arabic", "arabe", "arabisch");
        lang("it", "Italien", "italian", "italien", "italienisch");
        lang("nl", "Neerlandais", "dutch", "neerlandais", "niederlandisch", "nederlands");
        lang("pt", "Portugais", "portuguese", "portugais", "portugiesisch");
        lang("tr", "Turc", "turkish", "turc", "turkisch", "turkce");
        lang("ru", "Russe", "russian", "russe", "russisch");
        lang("zh", "Chinois", "chinese", "chinois", "chinesisch", "mandarin");
        lang("ja", "Japonais", "japanese", "japonais", "japanisch");
        lang("ko", "Coreen", "korean", "coreen", "koreanisch");
        lang("pl", "Polonais", "polish", "polonais", "polnisch");
        lang("sv", "Suedois", "swedish", "suedois", "schwedisch");
        lang("ro", "Roumain", "romanian", "roumain", "rumanisch");
        lang("hi", "Hindi", "hindi");
        lang("zgh", "Amazighe", "amazigh", "amazighe", "tamazight", "berbere", "berber", "tachelhit", "tarifit");
    }

    private Languages() {}

    private static void lang(String code, String nameFr, String... aliases) {
        NAMES_FR.put(code, nameFr);
        PATTERNS.put(code, Pattern.compile("\\b(?:" + String.join("|", aliases) + ")\\b"));
    }

    public static int rank(String level) {
        if (level == null) return -1;
        return LEVELS.indexOf(level.toUpperCase(Locale.ROOT));
    }

    public static String name(String code) {
        return NAMES_FR.getOrDefault(code, code);
    }

    /** Niveau exprime dans un extrait de texte (CECRL ou formulations courantes). */
    static String levelIn(String window) {
        Matcher m = CEFR.matcher(window);
        String best = null;
        while (m.find()) {
            String lvl = m.group(1).toUpperCase(Locale.ROOT);
            if (best == null || rank(lvl) < rank(best)) best = lvl; // le minimum exige
        }
        if (best != null) return best;
        if (window.matches("(?s).*(native|muttersprach|langue maternelle|bilingu).*")) return "C2";
        if (window.matches("(?s).*(fluent|fliessend|verhandlungssicher|courant|excellent|business|professional working|professionnel|sehr gut).*")) return "C1";
        if (window.matches("(?s).*(good|gute|bonne|solid|solide|working knowledge).*")) return "B2";
        if (window.matches("(?s).*(basic|grundkenntnisse|notions|elementary|debutant|beginner).*")) return "A2";
        return null;
    }

    private static final String SEPARATORS = ",;|\u2022\n";

    /** Fin du segment qui suit une mention : separateur, ou ligne suivante si le niveau est ecrit en dessous. */
    private static int segmentEnd(String folded, int end) {
        int limit = Math.min(folded.length(), end + 40);
        for (int i = end; i < limit; i++) {
            char c = folded.charAt(i);
            if (c == '\n' && folded.substring(end, i).replaceAll("[\\s:\\-()]", "").isEmpty()) continue;
            if (SEPARATORS.indexOf(c) >= 0) return i;
        }
        return limit;
    }

    /** Langues mentionnees avec leur niveau eventuel (utilise pour l'extraction de CV et le controle des faits). */
    public static List<Mention> mentions(String text) {
        String folded = Text.fold(text);
        List<Mention> result = new ArrayList<>();
        // Positions de toutes les mentions, pour que le niveau d'une langue ne soit pas lu sur sa voisine
        // (« Francais courant, Anglais B2, Allemand A2 »).
        TreeMap<Integer, Integer> spans = new TreeMap<>();
        Map<String, int[]> first = new LinkedHashMap<>();
        for (var e : PATTERNS.entrySet()) {
            Matcher m = e.getValue().matcher(folded);
            boolean found = false;
            while (m.find()) {
                spans.put(m.start(), m.end());
                if (!found) first.put(e.getKey(), new int[]{m.start(), m.end()});
                found = true;
            }
        }
        for (var e : first.entrySet()) {
            int s = e.getValue()[0], end = e.getValue()[1];
            int from = Math.max(0, s - 40);
            for (int i = s - 1; i >= from; i--) {
                if (SEPARATORS.indexOf(folded.charAt(i)) >= 0) { from = i + 1; break; }
            }
            var prev = spans.lowerEntry(s);
            if (prev != null && prev.getValue() > from) from = Math.min(prev.getValue(), s);
            int to = segmentEnd(folded, end);
            var next = spans.higherEntry(s);
            if (next != null && next.getKey() < to) to = next.getKey();
            result.add(new Mention(e.getKey(), levelIn(folded.substring(from, Math.max(from, to)))));
        }
        return result;
    }

    /** Exigences linguistiques d'une offre, explicites ou implicites (langue de redaction). */
    public static List<Requirement> requirements(String title, String description) {
        String folded = Text.fold((title == null ? "" : title) + "\n" + (description == null ? "" : description));
        Map<String, Requirement> result = new LinkedHashMap<>();
        for (var e : PATTERNS.entrySet()) {
            Matcher m = e.getValue().matcher(folded);
            while (m.find()) {
                String window = folded.substring(Math.max(0, m.start() - 60), Math.min(folded.length(), m.end() + 60));
                // On ignore les mentions sans lien avec une competence linguistique (ex. "German company").
                boolean skillContext = window.matches("(?s).*(language|langue|sprach|kenntnis|speak|parl|written|ecrit|spoken|oral|level|niveau|niveau|fluent|fliessend|courant|skills|proficien|maitrise|[abc][12]).*");
                if (!skillContext) continue;
                boolean optional = OPTIONAL.matcher(window).find();
                boolean required = !optional && REQUIRED.matcher(window).find();
                String level = levelIn(window);
                Requirement r = new Requirement(e.getKey(), level, required || (!optional && level != null), false);
                result.merge(e.getKey(), r, (a, b) -> a.required() ? a : b);
            }
        }
        String written = dominantLanguage(folded);
        if (written != null && !result.containsKey(written) && !"en".equals(written)) {
            result.put(written, new Requirement(written, "B2", false, true));
        }
        return new ArrayList<>(result.values());
    }

    /** Langue de redaction dominante d'un texte (heuristique par mots-outils). */
    public static String dominantLanguage(String text) {
        String folded = " " + Text.fold(text).replaceAll("[^a-z]+", " ") + " ";
        Map<String, String[]> stop = Map.of(
                "en", new String[]{"the", "and", "with", "you", "we", "our", "for", "will"},
                "fr", new String[]{"les", "des", "et", "vous", "nous", "pour", "avec", "une"},
                "de", new String[]{"und", "die", "der", "wir", "sie", "mit", "fur", "eine"});
        String best = null;
        int bestCount = 0;
        for (var e : stop.entrySet()) {
            int count = 0;
            for (String w : e.getValue()) {
                int idx = 0;
                String needle = " " + w + " ";
                while ((idx = folded.indexOf(needle, idx)) >= 0) {
                    count++;
                    idx += needle.length() - 1;
                }
            }
            if (count > bestCount) {
                bestCount = count;
                best = e.getKey();
            }
        }
        return bestCount >= 5 ? best : null;
    }
}
