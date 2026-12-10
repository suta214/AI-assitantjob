package com.jobagent.common;

import java.util.Set;

/** Detection simple de la langue d'un texte par mots frequents (sans service externe). */
public final class TextLanguage {

    /** Langues proposees pour un document. */
    public static final Set<String> SUPPORTED = Set.of("fr", "en", "de", "es", "it", "ar");

    private TextLanguage() {}

    /** Code de langue (fr, en, de, es, it, ar) ou null si le texte ne permet pas de conclure. */
    public static String detect(String text) {
        if (text == null || text.isBlank()) return null;
        String sample = text.length() > 20_000 ? text.substring(0, 20_000) : text;
        long arabic = sample.codePoints().filter(c -> c >= 0x0600 && c <= 0x06FF).count();
        long letters = sample.codePoints().filter(Character::isLetter).count();
        if (letters > 0 && arabic * 2 > letters) return "ar";
        String t = " " + Text.fold(sample).replaceAll("[^a-z0-9]+", " ") + " ";
        int fr = count(t, " le ", " la ", " les ", " et ", " des ", " vous ", " pour ", " avec ", " du ", " en ");
        int en = count(t, " the ", " and ", " you ", " with ", " our ", " for ", " we ", " of ", " in ");
        int de = count(t, " und ", " der ", " die ", " das ", " mit ", " wir ", " sie ", " fur ", " ich ");
        int es = count(t, " el ", " los ", " las ", " y ", " con ", " para ", " del ", " una ");
        int it = count(t, " il ", " gli ", " della ", " con ", " per ", " che ", " una ", " sono ");
        int best = Math.max(Math.max(Math.max(fr, en), Math.max(de, es)), it);
        if (best < 3) return null;
        if (best == fr) return "fr";
        if (best == en) return "en";
        if (best == de) return "de";
        if (best == es) return "es";
        return "it";
    }

    private static int count(String t, String... words) {
        int n = 0;
        for (String w : words) for (int i = t.indexOf(w); i >= 0; i = t.indexOf(w, i + 1)) n++;
        return n;
    }
}
