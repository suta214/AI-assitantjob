package com.jobagent.application;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

/** Mise en page minimale d'une lettre en PDF (A4, police standard), pour la joindre a un e-mail. */
public final class LetterPdf {
    private static final float MARGIN = 64, SIZE = 11, LEADING = 15.5f;

    private LetterPdf() {}

    public static byte[] render(String text) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            float width = PDRectangle.A4.getWidth() - 2 * MARGIN;
            List<String> lines = new ArrayList<>();
            for (String para : safe(text).split("\n", -1)) lines.addAll(wrap(para, font, width));
            PDPage page = null;
            PDPageContentStream cs = null;
            float y = 0;
            for (String line : lines) {
                if (cs == null || y < MARGIN) {
                    if (cs != null) { cs.endText(); cs.close(); }
                    page = new PDPage(PDRectangle.A4);
                    doc.addPage(page);
                    cs = new PDPageContentStream(doc, page);
                    cs.beginText();
                    cs.setFont(font, SIZE);
                    cs.setLeading(LEADING);
                    y = PDRectangle.A4.getHeight() - MARGIN;
                    cs.newLineAtOffset(MARGIN, y);
                }
                cs.showText(line);
                cs.newLine();
                y -= LEADING;
            }
            if (cs != null) { cs.endText(); cs.close(); }
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Mise en page PDF impossible", e);
        }
    }

    private static List<String> wrap(String para, PDType1Font font, float width) throws IOException {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : para.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (font.getStringWidth(candidate) / 1000 * SIZE > width && !line.isEmpty()) {
                out.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        out.add(line.toString());
        return out;
    }

    /** La police standard ne couvre que WinAnsi : on remplace les caracteres hors jeu (accents conserves). */
    static String safe(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.replace("\r", "").replace("\t", "    ")
                .replace('’', '\'').replace('‘', '\'').replace('“', '"').replace('”', '"')
                .replace('–', '-').replace('—', '-').replace('…', '.').replace(' ', ' ').replace(' ', ' '), Normalizer.Form.NFC);
        StringBuilder b = new StringBuilder();
        for (char c : n.toCharArray()) b.append(c == '\n' || (c >= 0x20 && c <= 0x7e) || (c >= 0xa0 && c <= 0xff) || c == '€' || c == 'œ' || c == 'Œ' ? c : '?');
        return b.toString();
    }
}
