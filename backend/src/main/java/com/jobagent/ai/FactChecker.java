package com.jobagent.ai;

import com.jobagent.application.Answer;
import com.jobagent.application.ConfirmationType;
import com.jobagent.common.Text;
import com.jobagent.matching.Languages;
import com.jobagent.matching.SkillVocabulary;
import com.jobagent.profile.ProfileData;
import com.jobagent.profile.WorkAuthStatus;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Controle deterministe des textes (generes ou modifies) contre les faits confirmes du profil.
 * Toute competence, langue, niveau, diplome, duree d'experience ou declaration de droit au travail non confirme
 * est une violation qui bloque l'approbation.
 */
public final class FactChecker {
    public record Result(List<String> violations, Set<ConfirmationType> requiredConfirmations) {}

    private static final Map<String, Pattern> DEGREES = new LinkedHashMap<>();
    private static final Pattern YEARS = Pattern.compile("(\\d{1,2})\\s*\\+?\\s*(?:years?|ans|annees|jahre|jahren)");
    private static final Pattern AUTH_CLAIM = Pattern.compile(
            "authori[sz]ed to work|right to work in|eligible to work|hold a (?:valid )?work permit|have a (?:valid )?work permit"
                    + "|do not require (?:visa )?sponsorship|don't require (?:visa )?sponsorship|no sponsorship (?:is )?required"
                    + "|permis de travail valide|autorisee? a travailler|autorisation de travail valide|sans besoin de visa"
                    + "|ne necessite pas de (?:visa|sponsoring)|arbeitserlaubnis (?:liegt vor|vorhanden)|besitze eine arbeitserlaubnis"
                    + "|benotige kein visum|kein visum erforderlich");
    private static final Map<ConfirmationType, Pattern> SENSITIVE = Map.of(
            ConfirmationType.VISA, Pattern.compile("visa|visum|sponsor|work permit|permis de travail|droit au travail|right to work|arbeitserlaubnis|aufenthalt|autorisation de travail"),
            ConfirmationType.SALARY, Pattern.compile("salary|salaire|remuneration|gehalt|pretentions|compensation|\\b\\d+\\s?(?:k|eur|euros?|mad|dh|chf)\\b|\\d\\s?€"),
            ConfirmationType.AVAILABILITY, Pattern.compile("available from|availability|disponible|disponibilite|verfugbar|start date|date de debut|preavis|notice period|kundigungsfrist|eintrittstermin|immediately available"),
            ConfirmationType.CONSENT, Pattern.compile("consent|consentement|einwilligung|rgpd|gdpr|data protection|protection des donnees|datenschutz"));

    static {
        DEGREES.put("master", Pattern.compile("\\b(master|mastere|msc|m\\.sc)\\b"));
        DEGREES.put("bachelor", Pattern.compile("\\b(bachelor|bsc|b\\.sc)\\b"));
        DEGREES.put("licence", Pattern.compile("\\blicence\\b"));
        DEGREES.put("doctorat", Pattern.compile("\\b(phd|ph\\.d|doctorat|doktor|doctorate)\\b"));
        DEGREES.put("mba", Pattern.compile("\\bmba\\b"));
        DEGREES.put("ingenieur", Pattern.compile("diplome d'ingenieur|ingenieur d'etat|diplom-ingenieur|engineering degree"));
        DEGREES.put("dut", Pattern.compile("\\b(dut|bts)\\b"));
    }

    private FactChecker() {}

    public static Result check(String coverLetter, String emailSubject, String emailBody, String cvVariant,
                               List<Answer> answers, ProfileData profile, String jobCountry) {
        return check(coverLetter, emailSubject, emailBody, cvVariant, answers, profile, jobCountry, null);
    }

    /** Le titre de l'offre peut etre cite tel quel (ex. "Developpeur Java") sans affirmer la competence. */
    public static Result check(String coverLetter, String emailSubject, String emailBody, String cvVariant,
                               List<Answer> answers, ProfileData profile, String jobCountry, String jobTitle) {
        List<String> violations = new ArrayList<>();
        StringBuilder all = new StringBuilder();
        for (String s : new String[]{coverLetter, emailSubject, emailBody, cvVariant}) if (s != null) all.append(s).append('\n');
        if (answers != null) for (Answer a : answers) if (a.answer() != null) all.append(a.answer()).append('\n');
        String text = all.toString();
        String folded = Text.fold(text);

        // 1. Competences
        Set<String> confirmed = new HashSet<>();
        for (var s : profile.confirmedSkills()) confirmed.add(SkillVocabulary.canonical(s.name()));
        // Le titre du profil et les intitules d'experiences confirmees sont des faits valides par l'utilisatrice.
        if (profile.headline() != null) confirmed.addAll(SkillVocabulary.find(profile.headline()));
        profile.experiences().stream().filter(e -> e.status() == com.jobagent.profile.FactStatus.CONFIRMED)
                .forEach(e -> confirmed.addAll(SkillVocabulary.find(e.title())));
        String skillText = jobTitle == null || jobTitle.isBlank() ? text
                : text.replaceAll("(?i)" + java.util.regex.Pattern.quote(jobTitle.trim()), " ");
        for (String skill : SkillVocabulary.find(skillText)) {
            if (!confirmed.contains(skill) && !("Spring".equals(skill) && confirmed.contains("Spring Boot"))) {
                violations.add("Competence non confirmee dans votre profil : " + skill);
            }
        }

        // 2. Langues et niveaux
        Map<String, ProfileData.Language> langs = new HashMap<>();
        for (var l : profile.confirmedLanguages()) langs.put(l.code(), l);
        for (var m : Languages.mentions(text)) {
            ProfileData.Language mine = langs.get(m.code());
            if (mine == null) {
                violations.add("Langue non confirmee dans votre profil : " + Languages.name(m.code()));
            } else if (m.level() != null && mine.level() != null && Languages.rank(m.level()) > Languages.rank(mine.level())) {
                violations.add("Niveau de " + Languages.name(m.code()).toLowerCase(Locale.ROOT) + " annonce (" + m.level()
                        + ") superieur a votre niveau confirme (" + mine.level() + ")");
            }
        }

        // 3. Diplomes
        StringBuilder edu = new StringBuilder();
        profile.education().stream().filter(e -> e.status() == com.jobagent.profile.FactStatus.CONFIRMED)
                .forEach(e -> edu.append(e.degree()).append(' ').append(e.field()).append(' ').append(e.school()).append('\n'));
        String eduFolded = Text.fold(edu.toString());
        for (var d : DEGREES.entrySet()) {
            if (d.getValue().matcher(folded).find() && !d.getValue().matcher(eduFolded).find()
                    && !eduFolded.contains(d.getKey())) {
                violations.add("Diplome non confirme mentionne : " + d.getKey());
            }
        }

        // 4. Duree d'experience
        Double years = profile.confirmedExperienceYears();
        Matcher ym = YEARS.matcher(folded);
        while (ym.find()) {
            String window = folded.substring(Math.max(0, ym.start() - 60), Math.min(folded.length(), ym.end() + 60));
            if (!window.matches("(?s).*(experience|erfahrung|berufserfahrung).*")) continue;
            int claimed = Integer.parseInt(ym.group(1));
            if (years == null || claimed > Math.ceil(years)) {
                violations.add("Duree d'experience annoncee (" + claimed + " ans) non confirmee par votre profil");
                break;
            }
        }

        // 5. Droit au travail
        if (AUTH_CLAIM.matcher(folded).find() && profile.workAuthorizationFor(jobCountry) != WorkAuthStatus.AUTHORIZED) {
            violations.add("Declaration de droit au travail" + (jobCountry == null ? "" : " en " + jobCountry)
                    + " non confirmee par votre profil");
        }

        // 6. Reponses incompletes
        if (answers != null) {
            for (Answer a : answers) {
                if (a.answer() == null || a.answer().isBlank() || Text.fold(a.answer()).contains(Text.fold(Prompts.MISSING))) {
                    violations.add("Reponse a completer : " + Text.truncate(a.question(), 120));
                }
            }
        }
        if (folded.contains(Text.fold(Prompts.MISSING))) {
            violations.add("Le texte contient une information a completer");
        }

        // Declarations sensibles exigeant une confirmation explicite
        Set<ConfirmationType> required = EnumSet.noneOf(ConfirmationType.class);
        for (var e : SENSITIVE.entrySet()) if (e.getValue().matcher(folded).find()) required.add(e.getKey());
        if (answers != null) for (Answer a : answers) if (a.category() != null) required.add(a.category());
        return new Result(new ArrayList<>(new LinkedHashSet<>(violations)), required);
    }
}
