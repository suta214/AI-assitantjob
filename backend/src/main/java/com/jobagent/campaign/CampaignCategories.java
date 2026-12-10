package com.jobagent.campaign;

import com.jobagent.job.OpportunityFamily;

import java.util.List;
import java.util.Map;

/** Categories proposees par famille. L'utilisateur peut en ajouter d'autres (customCategories), sans code. */
public final class CampaignCategories {
    public static final Map<OpportunityFamily, List<String>> BY_FAMILY = Map.of(
            OpportunityFamily.JOB, List.of("CDI", "CDD", "INTERNSHIP", "JUNIOR", "SENIOR", "GRADUATE", "FREELANCE",
                    "APPRENTICESHIP", "SPONTANEOUS"),
            OpportunityFamily.ACADEMIC, List.of("BACHELOR", "MASTER", "MBA", "PHD", "FUNDED_PHD", "ENGINEERING_SCHOOL",
                    "LANGUAGE_COURSE", "EXCHANGE", "MOBILITY"),
            OpportunityFamily.SCHOLARSHIP, List.of("SCHOLARSHIP", "FUNDED_PHD", "MOBILITY", "EXCHANGE"),
            OpportunityFamily.TRAINING, List.of("AUSBILDUNG", "DUAL_STUDIUM", "PROFESSIONAL_TRAINING", "LANGUAGE_COURSE"));

    private CampaignCategories() {}

    public static boolean allowed(OpportunityFamily family, String category) {
        return BY_FAMILY.getOrDefault(family, List.of()).contains(category);
    }
}
