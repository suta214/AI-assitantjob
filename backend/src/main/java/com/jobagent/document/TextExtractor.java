package com.jobagent.document;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jsoup.Jsoup;
import org.jsoup.parser.Parser;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Extraction du texte brut d'un PDF ou d'un DOCX (aucune macro ni contenu actif n'est execute). */
public final class TextExtractor {
    private static final long MAX_XML_BYTES = 20L * 1024 * 1024;

    private TextExtractor() {}

    public static String extract(byte[] content, String mime) throws IOException {
        if (FileTypeDetector.PDF.equals(mime)) {
            try (PDDocument doc = Loader.loadPDF(content)) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setEndPage(Math.min(doc.getNumberOfPages(), 20));
                return stripper.getText(doc);
            }
        }
        if (FileTypeDetector.DOCX.equals(mime)) {
            try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
                ZipEntry e;
                while ((e = zip.getNextEntry()) != null) {
                    if ("word/document.xml".equals(e.getName())) {
                        byte[] xml = zip.readNBytes((int) MAX_XML_BYTES);
                        String withBreaks = new String(xml, StandardCharsets.UTF_8)
                                .replaceAll("</w:p>", "\n</w:p>").replaceAll("<w:tab/>", "\t");
                        return Jsoup.parse(withBreaks, "", Parser.xmlParser()).wholeText();
                    }
                }
            }
            return "";
        }
        throw new IOException("Type non pris en charge pour l'extraction");
    }
}
