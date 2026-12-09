package com.jobagent.document;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Detection du type reel par signature binaire (le type MIME declare par le navigateur n'est pas fiable). */
public final class FileTypeDetector {
    public static final String PDF = "application/pdf";
    public static final String DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    public static final String PNG = "image/png";
    public static final String JPEG = "image/jpeg";

    private FileTypeDetector() {}

    public static Optional<String> detect(byte[] b) {
        if (b.length >= 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-') return Optional.of(PDF);
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return Optional.of(PNG);
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return Optional.of(JPEG);
        if (b.length >= 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4 && isDocx(b)) return Optional.of(DOCX);
        return Optional.empty();
    }

    private static boolean isDocx(byte[] b) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(b))) {
            ZipEntry e;
            int entries = 0;
            while ((e = zip.getNextEntry()) != null && entries++ < 200) {
                if ("word/document.xml".equals(e.getName())) return true;
            }
        } catch (IOException ignored) {
            return false;
        }
        return false;
    }

    public static String extension(String mime) {
        return switch (mime) {
            case PDF -> ".pdf";
            case DOCX -> ".docx";
            case PNG -> ".png";
            case JPEG -> ".jpg";
            default -> "";
        };
    }
}
