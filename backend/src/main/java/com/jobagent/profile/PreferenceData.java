package com.jobagent.profile;

import com.jobagent.job.ContractType;
import jakarta.validation.constraints.*;

import java.util.List;

public record PreferenceData(
        @Size(max = 20) List<@Size(max = 100) String> roles,
        @Size(max = 40) List<@Size(max = 60) String> keywords,
        @Size(max = 40) List<@Pattern(regexp = "^[A-Z]{2}$") String> countries,
        @Size(max = 40) List<@Size(max = 100) String> cities,
        RemotePolicy remotePolicy,
        @Size(max = 10) List<ContractType> contractTypes,
        @Min(0) Integer minSalary,
        @Size(max = 3) String salaryCurrency,
        @Size(max = 10) List<@Pattern(regexp = "^[a-z]{2,3}$") String> languages,
        @Min(0) @Max(40) Integer maxExperienceYears,
        boolean needsVisaSponsorship,
        @Size(max = 100) List<@Size(max = 200) String> excludedCompanies,
        @Size(max = 100) List<@Size(max = 100) String> excludedKeywords,
        @Pattern(regexp = "^(DAILY|TWICE_DAILY|WEEKLY)$") String searchFrequency,
        @Min(1) @Max(100) Integer prepareThreshold,
        @Min(0) @Max(100) Integer reviewThreshold) {

    public enum RemotePolicy { ANY, REMOTE_ONLY, HYBRID_OK, ONSITE_ONLY }

    public static PreferenceData defaults() {
        return new PreferenceData(List.of(), List.of(), List.of(), List.of(), RemotePolicy.ANY, List.of(), null, "MAD",
                List.of(), null, false, List.of(), List.of(), "DAILY", 75, 60);
    }

    public PreferenceData normalized() {
        int prepare = prepareThreshold == null ? 75 : prepareThreshold;
        int review = reviewThreshold == null ? 60 : Math.min(reviewThreshold, prepare);
        return new PreferenceData(nz(roles), nz(keywords), nz(countries), nz(cities),
                remotePolicy == null ? RemotePolicy.ANY : remotePolicy, nz(contractTypes), minSalary,
                salaryCurrency == null ? "MAD" : salaryCurrency, nz(languages), maxExperienceYears,
                needsVisaSponsorship, nz(excludedCompanies), nz(excludedKeywords),
                searchFrequency == null ? "DAILY" : searchFrequency, prepare, review);
    }

    private static <T> List<T> nz(List<T> l) { return l == null ? List.of() : l; }
}
