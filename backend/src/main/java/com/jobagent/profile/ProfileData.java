package com.jobagent.profile;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Contenu du profil candidat (stocke en JSON). */
public record ProfileData(
        @Size(max = 200) String fullName,
        @Size(max = 200) String headline,
        @Email @Size(max = 320) String email,
        @Size(max = 40) String phone,
        @Size(max = 120) String city,
        @Pattern(regexp = "^[A-Z]{2}$", message = "choisissez un pays dans la liste") String country,
        @Size(max = 3000) String summary,
        @Valid @Size(max = 100) List<Skill> skills,
        @Valid @Size(max = 20) List<Language> languages,
        @Valid @Size(max = 30) List<Experience> experiences,
        @Valid @Size(max = 20) List<Education> education,
        @DecimalMin("0") @DecimalMax("60") Double experienceYears,
        FactStatus experienceStatus,
        @Valid Availability availability,
        @Valid Mobility mobility,
        @Valid @Size(max = 40) List<WorkAuthorization> workAuthorizations,
        @Valid SalaryExpectation salaryExpectation,
        Instant updatedAt) {

    public record Skill(@NotBlank(message = "nom de la compétence obligatoire") @Size(max = 80) String name,
                        @Pattern(regexp = "^(BEGINNER|INTERMEDIATE|ADVANCED|EXPERT)$") String level,
                        @NotNull FactStatus status) {}

    public record Language(@NotBlank(message = "choisissez une langue dans la liste") @Pattern(regexp = "^[a-z]{2,3}$", message = "choisissez une langue dans la liste") String code,
                           @Size(max = 60) String name,
                           @Pattern(regexp = "^(A1|A2|B1|B2|C1|C2|NATIVE)$") String level,
                           boolean certified,
                           @NotNull FactStatus status) {}

    public record Experience(@NotBlank(message = "intitulé du poste obligatoire") @Size(max = 200) String title, @Size(max = 200) String company,
                             @Size(max = 200) String location,
                             @Pattern(regexp = "^\\d{4}-\\d{2}$", message = "date au format mois/année") String startDate,
                             @Pattern(regexp = "^\\d{4}-\\d{2}$", message = "date au format mois/année") String endDate,
                             @Size(max = 3000) String description,
                             @NotNull FactStatus status) {}

    public record Education(@NotBlank(message = "nom du diplôme obligatoire") @Size(max = 200) String degree, @Size(max = 200) String school,
                            @Size(max = 200) String field, @Min(1950) @Max(2100) Integer year,
                            @NotNull FactStatus status) {}

    public record Availability(LocalDate date, @Min(0) @Max(52) Integer noticeWeeks, FactStatus status) {}

    public record Mobility(@Size(max = 60) List<@Pattern(regexp = "^[A-Z]{2}$") String> countries,
                           Boolean willingToRelocate, FactStatus status) {}

    public record WorkAuthorization(@NotBlank @Pattern(regexp = "^[A-Z]{2}$") String country,
                                    @NotNull WorkAuthStatus status, @Size(max = 300) String note) {}

    public record SalaryExpectation(@Min(0) Integer min, @Size(max = 3) String currency, FactStatus status) {}

    public static ProfileData empty() {
        return new ProfileData(null, null, null, null, null, null, null, new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(), new ArrayList<>(), null, FactStatus.UNKNOWN,
                new Availability(null, null, FactStatus.UNKNOWN), new Mobility(new ArrayList<>(), null, FactStatus.UNKNOWN),
                new ArrayList<>(), null, null);
    }

    /** Normalise les listes nulles. */
    public ProfileData normalized() {
        return new ProfileData(fullName, headline, email, phone, city, country, summary,
                skills == null ? List.of() : skills, languages == null ? List.of() : languages,
                experiences == null ? List.of() : experiences, education == null ? List.of() : education,
                experienceYears, experienceStatus == null ? FactStatus.UNKNOWN : experienceStatus,
                availability == null ? new Availability(null, null, FactStatus.UNKNOWN) : availability,
                mobility == null ? new Mobility(List.of(), null, FactStatus.UNKNOWN)
                        : new Mobility(mobility.countries() == null ? List.of() : mobility.countries(),
                        mobility.willingToRelocate(), mobility.status() == null ? FactStatus.UNKNOWN : mobility.status()),
                workAuthorizations == null ? List.of() : workAuthorizations, salaryExpectation, updatedAt);
    }

    public ProfileData withUpdatedAt(Instant at) {
        return new ProfileData(fullName, headline, email, phone, city, country, summary, skills, languages,
                experiences, education, experienceYears, experienceStatus, availability, mobility,
                workAuthorizations, salaryExpectation, at);
    }

    public List<Skill> confirmedSkills() {
        return skills.stream().filter(s -> s.status() == FactStatus.CONFIRMED).toList();
    }

    public List<Language> confirmedLanguages() {
        return languages.stream().filter(l -> l.status() == FactStatus.CONFIRMED).toList();
    }

    public Double confirmedExperienceYears() {
        return experienceStatus == FactStatus.CONFIRMED ? experienceYears : null;
    }

    public WorkAuthStatus workAuthorizationFor(String countryCode) {
        if (countryCode == null) return WorkAuthStatus.UNKNOWN;
        return workAuthorizations.stream().filter(w -> countryCode.equalsIgnoreCase(w.country()))
                .map(WorkAuthorization::status).findFirst().orElse(WorkAuthStatus.UNKNOWN);
    }
}
