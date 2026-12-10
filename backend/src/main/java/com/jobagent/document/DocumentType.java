package com.jobagent.document;

/**
 * Types de pieces du dossier. CV : CV professionnel ; CV_ACADEMIC : CV pour les candidatures d'etudes ;
 * CERTIFICATE : attestation. Plusieurs versions par type sont conservees.
 */
public enum DocumentType {
    CV, CV_ACADEMIC, COVER_LETTER, DIPLOMA, TRANSCRIPT, LANGUAGE_CERT, RECOMMENDATION, PORTFOLIO, CERTIFICATE, OTHER;

    /** Les CV doivent etre des documents texte (PDF ou DOCX) pour pouvoir etre lus et adaptes. */
    public boolean isCv() {
        return this == CV || this == CV_ACADEMIC;
    }
}
