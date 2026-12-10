package com.jobagent.matching;

import com.jobagent.common.Text;
import com.jobagent.job.ContractType;
import com.jobagent.job.JobOffer;
import com.jobagent.job.OfferAnalyzer;
import com.jobagent.job.RemoteType;
import com.jobagent.job.VisaStatus;
import com.jobagent.profile.FactStatus;
import com.jobagent.profile.PreferenceData;
import com.jobagent.profile.ProfileData;
import com.jobagent.profile.WorkAuthStatus;

import java.util.*;

/**
 * Score explicable sur 100 : somme des poids x coefficient de correspondance (0..1).
 * Une incompatibilite imperative confirmee bloque la candidature quel que soit le score.
 * Une donnee inconnue est signalee ; si elle est determinante, l'eligibilite passe a NEEDS_CHECK.
 */
public final class Scorer {
    public static final String VERSION = "rules-v1";
    private static final Criterion.Status MET = Criterion.Status.MET;
    private static final Criterion.Status PARTIAL = Criterion.Status.PARTIAL;
    private static final Criterion.Status MISSING = Criterion.Status.MISSING;
    private static final Criterion.Status UNCERTAIN = Criterion.Status.UNCERTAIN;

    private Scorer() {}

    public static MatchResult score(ProfileData profile, PreferenceData prefs, JobOffer job) {
        List<String> blockers = new ArrayList<>();
        List<String> unknowns = new ArrayList<>();
        boolean determinantUnknown = false;
        String text = job.getTitle() + "\n" + job.getDescription();

        List<Criterion> criteria = new ArrayList<>();
        criteria.add(skills(profile, text));
        Criterion experience = experience(profile, prefs, job, unknowns);
        criteria.add(experience);

        LanguageOutcome lang = languages(profile, job);
        criteria.add(lang.criterion());
        blockers.addAll(lang.blockers());
        unknowns.addAll(lang.unknowns());
        determinantUnknown |= lang.determinantUnknown();

        VisaOutcome visa = visa(profile, prefs, job);
        criteria.add(visa.criterion());
        blockers.addAll(visa.blockers());
        unknowns.addAll(visa.unknowns());
        determinantUnknown |= visa.determinantUnknown();

        criteria.add(locationAndContract(profile, prefs, job));
        criteria.add(preferences(prefs, job, blockers));

        if (job.isExpired()) blockers.add("Offre expiree");
        else if (job.getDeadlineAt() != null && job.getDeadlineAt().isBefore(java.time.Instant.now())) {
            blockers.add("Date limite de candidature depassee");
        } else if (job.getAvailability() == com.jobagent.job.Availability.CLOSED) {
            blockers.add("Candidatures fermees selon la source");
        } else if (job.getAvailability() == com.jobagent.job.Availability.TO_VERIFY && job.getFamily() != null
                && job.getFamily() != com.jobagent.job.OpportunityFamily.JOB) {
            unknowns.add("Ouverture des candidatures a verifier sur le site officiel");
        }

        double total = criteria.stream().mapToDouble(c -> c.weight() * c.coefficient()).sum();
        int score = (int) Math.round(total);
        Eligibility eligibility = !blockers.isEmpty() ? Eligibility.BLOCKED
                : determinantUnknown ? Eligibility.NEEDS_CHECK : Eligibility.ELIGIBLE;
        Decision decision = !blockers.isEmpty() ? Decision.BLOCKED
                : score >= prefs.prepareThreshold() ? Decision.PREPARE
                : score >= prefs.reviewThreshold() ? Decision.REVIEW : Decision.ARCHIVE;
        return new MatchResult(score, decision, eligibility, criteria, blockers, unknowns, VERSION);
    }

    // --- Competences techniques (30) ---
    static Criterion skills(ProfileData profile, String text) {
        Set<String> required = SkillVocabulary.find(text);
        if (required.isEmpty()) {
            return Criterion.of("skills", "Competences techniques", 30, 0.5, UNCERTAIN,
                    "Aucune competence technique identifiee dans l'offre");
        }
        Map<String, FactStatus> mine = new HashMap<>();
        for (var s : profile.skills()) mine.merge(SkillVocabulary.canonical(s.name()), s.status(),
                (a, b) -> a == FactStatus.CONFIRMED ? a : b);
        double got = 0;
        List<String> ok = new ArrayList<>(), uncertain = new ArrayList<>(), missing = new ArrayList<>();
        for (String r : required) {
            FactStatus st = mine.get(r);
            if (st == FactStatus.CONFIRMED) { got += 1; ok.add(r); }
            else if (st == FactStatus.UNKNOWN) { got += 0.5; uncertain.add(r); }
            else missing.add(r);
        }
        // Les offres listent souvent des competences "bonus" : au-dela de 6 competences detectees, le denominateur est plafonne.
        double coef = got / Math.min(required.size(), 6);
        StringBuilder d = new StringBuilder();
        if (!ok.isEmpty()) d.append("Satisfaites : ").append(String.join(", ", ok)).append(". ");
        if (!uncertain.isEmpty()) d.append("A confirmer : ").append(String.join(", ", uncertain)).append(". ");
        if (!missing.isEmpty()) d.append("Manquantes : ").append(String.join(", ", missing)).append('.');
        Criterion.Status st = coef >= 0.8 ? MET : coef > 0 ? PARTIAL : MISSING;
        if (st != MET && !uncertain.isEmpty() && missing.isEmpty()) st = UNCERTAIN;
        return Criterion.of("skills", "Competences techniques", 30, coef, st, d.toString().trim());
    }

    // --- Experience et seniorite (20) ---
    static Criterion experience(ProfileData profile, PreferenceData prefs, JobOffer job, List<String> unknowns) {
        Integer req = OfferAnalyzer.requiredYears(job.getTitle(), job.getDescription());
        Double have = profile.confirmedExperienceYears();
        if (req == null) {
            boolean junior = OfferAnalyzer.isJuniorFriendly(job.getTitle(), job.getDescription());
            return Criterion.of("experience", "Experience et seniorite", 20, junior ? 1 : 0.7, junior ? MET : UNCERTAIN,
                    junior ? "Offre ouverte aux profils juniors" : "Experience requise non precisee");
        }
        if (have == null) {
            unknowns.add("Annees d'experience non confirmees dans le profil");
            return Criterion.of("experience", "Experience et seniorite", 20, req == 0 ? 1 : 0.5, req == 0 ? MET : UNCERTAIN,
                    "Exigence : " + req + " an(s) ; votre experience n'est pas confirmee");
        }
        double gap = req - have;
        double coef = gap <= 0 ? 1 : gap <= 1 ? 0.6 : gap <= 2 ? 0.3 : 0;
        Criterion.Status st = coef == 1 ? MET : coef > 0 ? PARTIAL : MISSING;
        return Criterion.of("experience", "Experience et seniorite", 20, coef, st,
                "Exigence : " + req + " an(s) ; vous : " + fmt(have) + " an(s)");
    }

    // --- Langues (15) ---
    record LanguageOutcome(Criterion criterion, List<String> blockers, List<String> unknowns, boolean determinantUnknown) {}

    static LanguageOutcome languages(ProfileData profile, JobOffer job) {
        List<Languages.Requirement> reqs = job.getLanguageRequirements();
        List<String> blockers = new ArrayList<>(), unknowns = new ArrayList<>(), details = new ArrayList<>();
        if (reqs.isEmpty()) {
            return new LanguageOutcome(Criterion.of("languages", "Langues", 15, 1, MET, "Aucune exigence linguistique detectee"),
                    blockers, unknowns, false);
        }
        Map<String, ProfileData.Language> mine = new HashMap<>();
        for (var l : profile.languages()) mine.put(l.code(), l);
        double sum = 0;
        int counted = 0;
        boolean determinant = false;
        for (var r : reqs) {
            String name = Languages.name(r.code());
            ProfileData.Language l = mine.get(r.code());
            int need = r.level() == null ? Languages.rank("B2") : Languages.rank(r.level());
            String needLabel = (r.level() == null ? "niveau non precise" : r.level()) + (r.implied() ? ", deduit de la langue de l'offre" : "")
                    + (r.required() ? ", exige" : "");
            counted++;
            if (l == null || l.status() == FactStatus.UNKNOWN || l.level() == null) {
                sum += 0.4;
                unknowns.add("Niveau de " + name.toLowerCase(Locale.ROOT) + " non confirme");
                if (r.required()) determinant = true;
                details.add(name + " (" + needLabel + ") : a confirmer");
                continue;
            }
            int have = Languages.rank(l.level());
            int gap = need - have;
            if (gap <= 0) { sum += 1; details.add(name + " : OK (" + l.level() + ")"); }
            else if (gap == 1) { sum += 0.5; details.add(name + " : " + l.level() + " pour " + needLabel); }
            else {
                details.add(name + " : " + l.level() + " pour " + needLabel);
                if (r.required() && r.level() != null) {
                    blockers.add("Niveau de " + name.toLowerCase(Locale.ROOT) + " exige (" + r.level()
                            + ") nettement superieur a votre niveau confirme (" + l.level() + ")");
                }
            }
        }
        double coef = counted == 0 ? 1 : sum / counted;
        Criterion.Status st = coef >= 0.99 ? MET : determinant || (coef > 0 && coef < 0.99 && !unknowns.isEmpty()) ? UNCERTAIN
                : coef > 0 ? PARTIAL : MISSING;
        return new LanguageOutcome(Criterion.of("languages", "Langues", 15, coef, st, String.join(" ; ", details)),
                blockers, unknowns, determinant);
    }

    /** Nom du pays en francais (ex. MA -> Maroc), ou le code s il est inconnu. */
    static String countryName(String code) {
        if (code == null) return "";
        String n = new Locale("", code).getDisplayCountry(Locale.FRENCH);
        return n == null || n.isBlank() || n.equalsIgnoreCase(code) ? code : n;
    }

    // --- Visa et droit au travail (20) ---
    record VisaOutcome(Criterion criterion, List<String> blockers, List<String> unknowns, boolean determinantUnknown) {}

    static VisaOutcome visa(ProfileData profile, PreferenceData prefs, JobOffer job) {
        List<String> blockers = new ArrayList<>(), unknowns = new ArrayList<>();
        String country = job.getCountry();
        VisaStatus visa = job.getVisaStatus();
        if (country == null) {
            if (job.getRemoteType() == RemoteType.REMOTE) {
                unknowns.add("Zone geographique autorisee pour le teletravail non precisee");
                return new VisaOutcome(Criterion.of("visa", "Visa et droit au travail", 20, 0.6, UNCERTAIN,
                        "Poste a distance, pays de rattachement non precise"), blockers, unknowns, false);
            }
            unknowns.add("Pays du poste non identifie");
            return new VisaOutcome(Criterion.of("visa", "Visa et droit au travail", 20, 0.5, UNCERTAIN,
                    "Pays du poste non identifie"), blockers, unknowns, true);
        }
        WorkAuthStatus auth = profile.workAuthorizationFor(country);
        if (auth == WorkAuthStatus.UNKNOWN && country.equalsIgnoreCase(profile.country())) {
            // Offre dans le pays de residence : aucun visa a demander. Le droit au travail est presume,
            // sauf si le profil indique explicitement le contraire (entree NOT_AUTHORIZED, traitee plus bas).
            return new VisaOutcome(Criterion.of("visa", "Visa et droit au travail", 20, 1, MET,
                    "Offre dans votre pays de residence (" + countryName(country) + ") : pas de visa necessaire"),
                    blockers, unknowns, false);
        }
        if (auth == WorkAuthStatus.UNKNOWN && prefs.needsVisaSponsorship() && !country.equalsIgnoreCase(profile.country())) {
            auth = WorkAuthStatus.NOT_AUTHORIZED; // l'utilisatrice a declare avoir besoin d'un sponsoring hors de son pays
        }
        String visaLabel = switch (visa) {
            case CONFIRMED -> "sponsoring propose par l'offre";
            case REFUSED -> "sponsoring explicitement exclu par l'offre";
            case UNKNOWN -> "sponsoring non mentionne";
        };
        return switch (auth) {
            case AUTHORIZED -> new VisaOutcome(Criterion.of("visa", "Visa et droit au travail", 20, 1, MET,
                    "Droit au travail confirme en " + countryName(country)), blockers, unknowns, false);
            case NOT_AUTHORIZED -> switch (visa) {
                case CONFIRMED -> new VisaOutcome(Criterion.of("visa", "Visa et droit au travail", 20, 1, MET,
                        "Pas de droit au travail en " + countryName(country) + ", mais " + visaLabel), blockers, unknowns, false);
                case REFUSED -> {
                    blockers.add("Visa incompatible : " + visaLabel + " et pas de droit au travail en " + countryName(country));
                    yield new VisaOutcome(Criterion.of("visa", "Visa et droit au travail", 20, 0, MISSING,
                            "Pas de droit au travail en " + countryName(country) + " ; " + visaLabel), blockers, unknowns, false);
                }
                case UNKNOWN -> {
                    unknowns.add("Sponsoring de visa non mentionne : a verifier aupres du recruteur");
                    yield new VisaOutcome(Criterion.of("visa", "Visa et droit au travail", 20, 0.3, UNCERTAIN,
                            "Pas de droit au travail en " + countryName(country) + " ; " + visaLabel), blockers, unknowns, true);
                }
            };
            case UNKNOWN -> {
                unknowns.add("Droit au travail en " + countryName(country) + " non renseigne dans le profil");
                double coef = visa == VisaStatus.CONFIRMED ? 0.8 : visa == VisaStatus.UNKNOWN ? 0.4 : 0;
                yield new VisaOutcome(Criterion.of("visa", "Visa et droit au travail", 20, coef,
                        visa == VisaStatus.REFUSED ? MISSING : UNCERTAIN,
                        "Droit au travail en " + countryName(country) + " inconnu ; " + visaLabel), blockers, unknowns, true);
            }
        };
    }

    // --- Localisation (5) et contrat (5) ---
    static Criterion locationAndContract(ProfileData profile, PreferenceData prefs, JobOffer job) {
        double loc;
        String locDetail;
        String country = job.getCountry();
        boolean remotePolicyConflict = (prefs.remotePolicy() == PreferenceData.RemotePolicy.REMOTE_ONLY && job.getRemoteType() == RemoteType.ONSITE)
                || (prefs.remotePolicy() == PreferenceData.RemotePolicy.ONSITE_ONLY && job.getRemoteType() == RemoteType.REMOTE);
        if (remotePolicyConflict) {
            loc = 0;
            locDetail = "Mode de travail incompatible avec vos preferences";
        } else if (job.getRemoteType() == RemoteType.REMOTE) {
            loc = 1;
            locDetail = "Teletravail";
        } else if (prefs.countries().isEmpty() || (country != null && prefs.countries().contains(country))) {
            loc = 1;
            locDetail = country == null ? "Localisation non precisee" : "Pays souhaite (" + country + ")";
            if (country == null) loc = 0.5;
        } else if (country != null && profile.mobility().countries().contains(country)) {
            loc = 0.7;
            locDetail = "Pays dans votre mobilite (" + country + ")";
        } else {
            loc = country == null ? 0.5 : 0;
            locDetail = country == null ? "Localisation non precisee" : "Pays hors de vos preferences (" + country + ")";
        }
        double ct;
        String ctDetail;
        ContractType c = job.getContractType();
        if (c == null) { ct = 0.5; ctDetail = "contrat non precise"; }
        else if (prefs.contractTypes().isEmpty() || prefs.contractTypes().contains(c)) { ct = 1; ctDetail = "contrat " + c; }
        else { ct = 0; ctDetail = "contrat " + c + " hors preferences"; }
        double coef = (loc + ct) / 2;
        Criterion.Status st = coef >= 0.99 ? MET : (c == null || country == null) && coef > 0 ? UNCERTAIN : coef > 0 ? PARTIAL : MISSING;
        return Criterion.of("location", "Localisation et contrat", 10, coef, st, locDetail + " ; " + ctDetail);
    }

    // --- Preferences complementaires (5) ---
    static Criterion preferences(PreferenceData prefs, JobOffer job, List<String> blockers) {
        String title = Text.fold(job.getTitle());
        String all = Text.fold(job.getTitle() + " " + job.getDescription());
        String company = Text.fold(job.getCompany());
        for (String ex : prefs.excludedCompanies()) {
            if (!ex.isBlank() && !company.isBlank() && company.contains(Text.fold(ex))) {
                blockers.add("Entreprise exclue par vos preferences (" + ex + ")");
            }
        }
        for (String ex : prefs.excludedKeywords()) {
            if (!ex.isBlank() && title.matches(".*\\b" + java.util.regex.Pattern.quote(Text.fold(ex)) + "\\b.*")) {
                blockers.add("Mot-cle exclu present dans l'intitule (" + ex + ")");
            }
        }
        boolean roleMatch = prefs.roles().stream().anyMatch(r -> tokens(r).stream().anyMatch(title::contains));
        boolean keywordMatch = prefs.keywords().stream().anyMatch(k -> !k.isBlank() && all.contains(Text.fold(k)));
        if (prefs.roles().isEmpty() && prefs.keywords().isEmpty()) {
            return Criterion.of("preferences", "Preferences complementaires", 5, 0.5, UNCERTAIN, "Aucun metier ni mot-cle configure");
        }
        double coef = roleMatch ? 1 : keywordMatch ? 0.6 : 0.2;
        return Criterion.of("preferences", "Preferences complementaires", 5, coef, roleMatch ? MET : keywordMatch ? PARTIAL : MISSING,
                roleMatch ? "Intitule proche d'un metier recherche" : keywordMatch ? "Mots-cles presents" : "Peu de lien avec les metiers recherches");
    }

    /** Mots significatifs d'un intitule de metier recherche (ex. "Developpeur Java" -> developpeur, java). */
    public static List<String> tokens(String role) {
        List<String> out = new ArrayList<>();
        for (String w : Text.fold(role).split("[^a-z0-9+#.]+")) {
            if (w.length() >= 3 && !Set.of("les", "des", "and", "the", "for", "und", "der", "die", "pour").contains(w)) out.add(w);
        }
        return out;
    }

    private static String fmt(double d) {
        return d == Math.floor(d) ? String.valueOf((int) d) : String.valueOf(d);
    }
}
