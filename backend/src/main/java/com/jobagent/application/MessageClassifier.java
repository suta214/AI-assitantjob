package com.jobagent.application;

import com.jobagent.common.Text;

import java.util.regex.Pattern;

/** Suggestion de classement d'une reponse (fr / en / de). Toujours confirmee par l'utilisatrice avant effet. */
final class MessageClassifier {
    private static final Pattern REJECTION = Pattern.compile(
            "regret|malheureusement|pas retenu|ne pas donner suite|pas donne suite|autre candidat|unfortunately|not (?:been )?selected"
                    + "|not moving forward|other candidates|leider|absage|nicht berucksichtigen|anderen bewerber");
    private static final Pattern INTERVIEW = Pattern.compile(
            "entretien|entrevue|rendez-vous|interview|call with|schedule a (?:call|meeting)|vorstellungsgesprach|kennenlernen|gesprach");
    private static final Pattern INFO = Pattern.compile(
            "pourriez-vous|merci de (?:nous )?(?:envoyer|transmettre|fournir)|document(?:s)? (?:manquant|complementaire)|could you (?:send|provide)"
                    + "|please (?:send|provide)|additional (?:documents|information)|bitte (?:senden|schicken)|unterlagen");
    private static final Pattern ACK = Pattern.compile(
            "bien recu|accuse de reception|nous avons recu|we (?:have )?received|thank you for (?:your )?appl|eingegangen|eingangsbestatigung");

    private MessageClassifier() {}

    static Message.Classification suggest(String subject, String body) {
        String t = Text.fold((subject == null ? "" : subject) + "\n" + (body == null ? "" : body));
        if (REJECTION.matcher(t).find()) return Message.Classification.REJECTION;
        if (INTERVIEW.matcher(t).find()) return Message.Classification.INTERVIEW;
        if (INFO.matcher(t).find()) return Message.Classification.INFO_REQUEST;
        if (ACK.matcher(t).find()) return Message.Classification.ACKNOWLEDGEMENT;
        return Message.Classification.OTHER;
    }
}
