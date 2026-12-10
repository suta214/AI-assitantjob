package com.jobagent.campaign;

import com.jobagent.common.Text;
import com.jobagent.job.RemoteType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Criteres d'une campagne, stockes en JSON et versionnes (criteria_version). Aucun pays, metier ou domaine
 * n'est code en dur : tout vient de l'utilisateur. Les listes absentes sont lues comme vides.
 */
public record CampaignCriteria(
        @Valid Geo geo,
        @Size(max = 20) List<@Pattern(regexp = "^[A-Za-z_]{2,40}$") String> categories,
        @Size(max = 20) List<@Size(max = 60) String> customCategories,
        @Size(max = 30) List<@Size(max = 120) String> titles,
        @Size(max = 30) List<@Size(max = 100) String> domains,
        @Size(max = 50) List<@Size(max = 60) String> skills,
        @Size(max = 30) List<@Size(max = 100) String> sectors,
        @Size(max = 50) List<@Size(max = 60) String> requiredKeywords,
        @Size(max = 100) List<@Size(max = 60) String> excludedKeywords,
        @Size(max = 100) List<@Size(max = 200) String> targetOrganizations,
        @Size(max = 200) List<@Size(max = 200) String> excludedOrganizations,
        @Size(max = 10) List<@Valid LanguageRequirement> languages,
        @Min(1) @Max(365) Integer publishedWithinDays,
        @Valid JobCriteria job,
        @Valid AcademicCriteria academic) {

    public static final Set<String> CONTINENTS = Set.of("AF", "AN", "AS", "EU", "NA", "OC", "SA");

    public record LanguageRequirement(@NotBlank @Pattern(regexp = "^[a-z]{2,3}$") String code,
                                      @Pattern(regexp = "^(A1|A2|B1|B2|C1|C2|NATIVE)$") String level) {}

    public enum WorkMode { ONSITE, HYBRID, REMOTE }
    /** ANYWHERE : teletravail sans restriction ; FROM_RESIDENCE : accessible depuis le pays de residence. */
    public enum RemoteScope { ANYWHERE, FROM_RESIDENCE }

    public record Geo(boolean worldwide,
                      @Size(max = 7) List<@Pattern(regexp = "^[A-Za-z]{2}$") String> continents,
                      @Size(max = 250) List<@Pattern(regexp = "^[A-Za-z]{2}$") String> countries,
                      @Size(max = 50) List<@Size(max = 120) String> regions,
                      @Size(max = 100) List<@Size(max = 120) String> cities,
                      @Size(max = 250) List<@Pattern(regexp = "^[A-Za-z]{2}$") String> excludedCountries,
                      @Size(max = 100) List<@Size(max = 120) String> excludedCities,
                      @Size(max = 3) List<WorkMode> workModes,
                      RemoteScope remoteScope) {

        public Geo normalized() {
            return new Geo(worldwide, codes(continents), codes(countries), texts(regions), texts(cities),
                    codes(excludedCountries), texts(excludedCities),
                    workModes == null ? List.of() : workModes.stream().filter(Objects::nonNull).distinct().toList(),
                    remoteScope == null ? RemoteScope.ANYWHERE : remoteScope);
        }

        boolean unrestricted() {
            return worldwide || (continents.isEmpty() && countries.isEmpty() && regions.isEmpty() && cities.isEmpty());
        }

        /**
         * L'opportunite entre-t-elle dans la zone de la campagne ? Les exclusions sont toujours prioritaires.
         * Pays ou lieu inconnus : acceptee (le statut « a verifier » est porte par l'analyse, pas par ce filtre).
         *
         * @param continentOf code continent d'un pays ISO (ex. MA -> AF), null si inconnu
         */
        public boolean accepts(String country, String location, RemoteType remote, String residenceCountry,
                               Function<String, String> continentOf) {
            Geo g = normalized();
            String c = country == null ? null : country.toUpperCase(Locale.ROOT);
            String loc = Text.fold(location);
            if (c != null && g.excludedCountries().contains(c)) return false;
            if (!loc.isBlank() && g.excludedCities().stream().anyMatch(x -> containsWord(loc, Text.fold(x)))) return false;

            RemoteType r = remote == null ? RemoteType.UNKNOWN : remote;
            if (!g.workModes().isEmpty()) {
                WorkMode mode = switch (r) {
                    case REMOTE -> WorkMode.REMOTE;
                    case HYBRID -> WorkMode.HYBRID;
                    case ONSITE -> WorkMode.ONSITE;
                    default -> null;
                };
                if (mode != null && !g.workModes().contains(mode)) return false;
            }
            if (r == RemoteType.REMOTE) {
                if (g.remoteScope() == RemoteScope.ANYWHERE) return true;
                if (c == null || c.equalsIgnoreCase(residenceCountry)) return true;
            }
            if (g.unrestricted() || c == null && loc.isBlank()) return true;
            if (c != null && g.countries().contains(c)) return true;
            if (c != null && continentOf != null && g.continents().contains(continentOf.apply(c))) return true;
            if (!loc.isBlank() && g.cities().stream().anyMatch(x -> containsWord(loc, Text.fold(x)))) return true;
            return !loc.isBlank() && g.regions().stream().anyMatch(x -> containsWord(loc, Text.fold(x)));
        }
    }

    public enum VisaRequirement { REQUIRED, OPTIONAL, NOT_NEEDED }

    public record JobCriteria(@Min(0) @Max(50) Integer experienceMin,
                              @Min(0) @Max(50) Integer experienceMax,
                              @Size(max = 60) String educationLevel,
                              @Min(0) Integer salaryMin,
                              @Min(0) Integer salaryMax,
                              @Pattern(regexp = "^[A-Z]{3}$") String currency,
                              VisaRequirement visa,
                              LocalDate availableFrom) {}

    public enum InstitutionType { ANY, PUBLIC, PRIVATE }
    public enum Funding { ANY, PARTIAL, FULL }

    public record AcademicCriteria(@Size(max = 100) String speciality,
                                   InstitutionType institutionType,
                                   @Size(max = 10) List<@Pattern(regexp = "^[a-z]{2,3}$") String> teachingLanguages,
                                   @Size(max = 10) List<@Size(max = 40) String> certifications,
                                   @Min(0) Integer maxTuition,
                                   @Min(0) Integer maxApplicationFee,
                                   @Min(0) Integer monthlyBudget,
                                   @Pattern(regexp = "^[A-Z]{3}$") String currency,
                                   boolean scholarshipRequired,
                                   Funding funding,
                                   @Size(max = 20) List<@Size(max = 120) String> acceptedDiplomas,
                                   @DecimalMin("0") @DecimalMax("100") Double minGrade,
                                   @Size(max = 20) String intake,
                                   LocalDate deadlineAfter,
                                   boolean withoutGreGmat,
                                   boolean conditionalAdmission,
                                   boolean workWhileStudying) {}

    public static CampaignCriteria empty() {
        return new CampaignCriteria(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null)
                .normalized();
    }

    public CampaignCriteria normalized() {
        Geo g = (geo == null ? new Geo(true, null, null, null, null, null, null, null, null) : geo).normalized();
        return new CampaignCriteria(g, codes(categories), texts(customCategories), texts(titles), texts(domains),
                texts(skills), texts(sectors), texts(requiredKeywords), texts(excludedKeywords),
                texts(targetOrganizations), texts(excludedOrganizations),
                languages == null ? List.of() : languages.stream().filter(Objects::nonNull)
                        .filter(l -> !Text.isBlank(l.code())).distinct().toList(),
                publishedWithinDays, job, academic);
    }

    /** Ensemble des codes pays utilises (inclusions et exclusions), pour validation. */
    public List<String> allCountryCodes() {
        Geo g = geo == null ? null : geo.normalized();
        return g == null ? List.of() : Stream.concat(g.countries().stream(), g.excludedCountries().stream()).toList();
    }

    private static List<String> codes(List<String> in) {
        return in == null ? List.of() : in.stream().filter(Objects::nonNull).map(String::trim)
                .map(s -> s.toUpperCase(Locale.ROOT)).filter(s -> !s.isEmpty()).distinct().toList();
    }

    private static List<String> texts(List<String> in) {
        if (in == null) return List.of();
        LinkedHashMap<String, String> byKey = new LinkedHashMap<>();
        for (String s : in) {
            String t = Text.clean(s);
            if (!Text.isBlank(t)) byKey.putIfAbsent(Text.fold(t), t);
        }
        return List.copyOf(byKey.values());
    }

    private static boolean containsWord(String haystack, String needle) {
        if (needle.isBlank()) return false;
        return (" " + haystack.replaceAll("[^a-z0-9]+", " ") + " ").contains(" " + needle.replaceAll("[^a-z0-9]+", " ").trim() + " ");
    }
}
