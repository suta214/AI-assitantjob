package com.jobagent.mail;

/**
 * SENT : confirme par le fournisseur ; REJECTED : refuse avant envoi (aucun message parti) ;
 * UNCERTAIN : issue inconnue (delai depasse, erreur reseau, 5xx) -> statut "a verifier", jamais de renvoi automatique.
 */
public record SendResult(Outcome outcome, String externalId, String threadId, String error) {
    public enum Outcome { SENT, REJECTED, UNCERTAIN }

    public static SendResult sent(String id, String thread) { return new SendResult(Outcome.SENT, id, thread, null); }

    public static SendResult rejected(String error) { return new SendResult(Outcome.REJECTED, null, null, error); }

    public static SendResult uncertain(String error) { return new SendResult(Outcome.UNCERTAIN, null, null, error); }
}
