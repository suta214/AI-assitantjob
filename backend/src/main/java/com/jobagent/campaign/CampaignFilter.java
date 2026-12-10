package com.jobagent.campaign;

import com.jobagent.common.Text;
import com.jobagent.job.Availability;
import com.jobagent.job.ContractType;
import com.jobagent.job.JobOffer;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Une opportunite collectee correspond-elle a une campagne ? Filtre strict sur ce qui est certain
 * (zone, exclusions, type de contrat connu, fraicheur) ; ce qui est incertain est laisse a l'analyse
 * de compatibilite, qui le signale « a verifier » au lieu de l'eliminer.
 */
public final class CampaignFilter {
    private CampaignFilter() {}

    /** Motif du rejet, ou vide si l'opportunite est retenue. */
    public static Optional<String> reject(CampaignCriteria criteria, JobOffer job, String residenceCountry,
                                          Function<String, String> continentOf, Instant now) {
        CampaignCriteria c = criteria.normalized();
        String title = Text.fold(job.getTitle());
        String text = title + " " + Text.fold(job.getDescription());

        if (job.isExpired() || job.getAvailability() == Availability.CLOSED) return Optional.of("offre fermée");
        if (!c.geo().workModes().isEmpty() && job.getRemoteType() != null) {
            CampaignCriteria.WorkMode mode = switch (job.getRemoteType()) {
                case REMOTE -> CampaignCriteria.WorkMode.REMOTE;
                case HYBRID -> CampaignCriteria.WorkMode.HYBRID;
                case ONSITE -> CampaignCriteria.WorkMode.ONSITE;
                default -> null;
            };
            if (mode != null && !c.geo().workModes().contains(mode)) return Optional.of("mode de travail non recherché");
        }
        if (!c.geo().accepts(job.getCountry(), job.getLocation(), job.getRemoteType(), residenceCountry, continentOf)) {
            return Optional.of("hors zone");
        }
        String company = Text.fold(job.getCompany());
        if (!company.isBlank() && c.excludedOrganizations().stream().map(Text::fold).anyMatch(company::contains)) {
            return Optional.of("organisation exclue");
        }
        for (String k : c.excludedKeywords()) {
            if (containsWord(title, Text.fold(k))) return Optional.of("mot-clé exclu : " + k);
        }
        for (String k : c.requiredKeywords()) {
            if (!containsWord(text, Text.fold(k))) return Optional.of("mot-clé obligatoire absent : " + k);
        }
        if (c.publishedWithinDays() != null && job.getPublishedAt() != null
                && job.getPublishedAt().isBefore(now.minus(Duration.ofDays(c.publishedWithinDays())))) {
            return Optional.of("publiée depuis plus de " + c.publishedWithinDays() + " jours");
        }
        if (!categoryAccepted(c.categories(), job, title)) return Optional.of("catégorie non recherchée");
        if (!relevant(c, text)) return Optional.of("sans rapport avec les postes ou compétences recherchés");
        return Optional.empty();
    }

    /** Type de contrat connu et incompatible avec les categories choisies : rejet. Inconnu : conserve. */
    static boolean categoryAccepted(List<String> categories, JobOffer job, String foldedTitle) {
        if (categories.isEmpty()) return true;
        if (categories.contains("JUNIOR") && containsWord(foldedTitle, "junior")) return true;
        if (categories.contains("SENIOR") && containsWord(foldedTitle, "senior")) return true;
        ContractType ct = job.getContractType();
        if (ct == null || ct == ContractType.OTHER) return true;
        Set<String> accepted = new java.util.HashSet<>(categories);
        if (accepted.contains("APPRENTICESHIP")) { accepted.add("AUSBILDUNG"); accepted.add("DUAL_STUDIUM"); }
        if (accepted.contains("JUNIOR") || accepted.contains("SENIOR")) { accepted.add("CDI"); accepted.add("CDD"); }
        return accepted.contains(ct.name());
    }

    /**
     * Pertinence : si la campagne nomme des postes, formations ou competences, au moins l'un d'eux doit
     * apparaitre dans l'offre (sinon une source generaliste remonterait tout son catalogue).
     */
    static boolean relevant(CampaignCriteria c, String foldedText) {
        List<String> terms = new java.util.ArrayList<>();
        terms.addAll(c.titles());
        terms.addAll(c.skills());
        terms.addAll(c.domains());
        if (terms.isEmpty()) return true;
        for (String t : terms) {
            String f = Text.fold(t);
            if (containsWord(foldedText, f)) return true;
            // Intitule en plusieurs mots : tous les mots significatifs presents suffisent (« developpeur java »)
            String[] words = f.split("[^a-z0-9+#]+");
            long significant = java.util.Arrays.stream(words).filter(w -> w.length() > 2).count();
            if (significant > 1 && java.util.Arrays.stream(words).filter(w -> w.length() > 2)
                    .allMatch(w -> containsWord(foldedText, w))) return true;
        }
        return false;
    }

    static boolean containsWord(String haystack, String needle) {
        if (needle == null || needle.isBlank()) return false;
        String h = " " + haystack.replaceAll("[^a-z0-9+#]+", " ") + " ";
        String n = " " + needle.replaceAll("[^a-z0-9+#]+", " ").trim() + " ";
        return h.contains(n);
    }
}
