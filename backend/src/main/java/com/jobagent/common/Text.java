package com.jobagent.common;

import java.text.Normalizer;
import java.util.Locale;

public final class Text {
    private Text() {}

    /** Minuscules sans accents, pour les comparaisons tolerantes. */
    public static String fold(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.toLowerCase(Locale.ROOT).replace('ß', 's');
    }

    public static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    public static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    /** Retire les caracteres de controle (hors retours a la ligne / tabulations). */
    public static String clean(String s) {
        if (s == null) return null;
        return s.replaceAll("[\\p{Cntrl}&&[^\\n\\t\\r]]", "").trim();
    }
}
