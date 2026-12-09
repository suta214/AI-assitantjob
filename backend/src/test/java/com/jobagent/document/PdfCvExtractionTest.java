package com.jobagent.document;

import com.jobagent.matching.Languages;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Chaine reelle PDF -> texte -> analyse, sur des CV PDF fictifs generes pour le test. */
class PdfCvExtractionTest {
    private record Block(float x, float y, List<String> lines) {}

    private static byte[] pdf(Block... blocks) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            var font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                for (Block b : blocks) {
                    cs.beginText();
                    cs.setFont(font, 10);
                    cs.setLeading(14);
                    cs.newLineAtOffset(b.x(), b.y());
                    for (String l : b.lines()) {
                        cs.showText(l);
                        cs.newLine();
                    }
                    cs.endText();
                }
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static final List<String> MAIN = List.of(
            "EXPÉRIENCES PROFESSIONNELLES",
            "Développeuse Java - Société Fictive SA",
            "Mars 2022 - Présent",
            "• Développement d'API REST avec Spring Boot",
            "FORMATION",
            "Master en Génie Logiciel - Université Fictive de Rabat",
            "2021");

    @Test
    void cvPdfUneColonne() throws Exception {
        var lines = new java.util.ArrayList<>(List.of("SARA EXEMPLE", "Développeuse Full Stack",
                "sara.exemple@example.com | +212 600 000 000"));
        lines.addAll(MAIN);
        lines.addAll(List.of("LANGUES", "Français courant, Anglais B2"));
        String text = TextExtractor.extract(pdf(new Block(50, 740, lines)), FileTypeDetector.PDF);
        verifier(text);
    }

    @Test
    void cvPdfDeuxColonnesAvecBarreLaterale() throws Exception {
        Block side = new Block(40, 740, List.of("SARA EXEMPLE", "Développeuse Full Stack",
                "sara.exemple@example.com", "+212 600 000 000", "LANGUES", "Français courant", "Anglais B2"));
        Block main = new Block(240, 740, MAIN);
        String text = TextExtractor.extract(pdf(side, main), FileTypeDetector.PDF);
        verifier(text);
    }

    private static void verifier(String text) {
        var p = CvParser.parse(text);
        assertThat(p.fullName()).as(text).isEqualTo("Sara Exemple");
        assertThat(p.experiences()).as(text).hasSize(1);
        assertThat(p.experiences().get(0).title()).isEqualTo("Développeuse Java");
        assertThat(p.experiences().get(0).company()).isEqualTo("Société Fictive SA");
        assertThat(p.experiences().get(0).startDate()).isEqualTo("2022-03");
        assertThat(p.education()).as(text).hasSize(1);
        assertThat(p.education().get(0).school()).isEqualTo("Université Fictive de Rabat");
        assertThat(p.education().get(0).year()).isEqualTo(2021);
        var langs = Languages.mentions(text);
        assertThat(langs).extracting(Languages.Mention::code).contains("fr", "en");
        assertThat(langs).filteredOn(m -> m.code().equals("en")).extracting(Languages.Mention::level).containsExactly("B2");
    }
}
