package com.jobagent.application;

import com.jobagent.common.Json;
import com.jobagent.profile.FactStatus;
import com.jobagent.profile.ProfileData;
import com.jobagent.profile.WorkAuthStatus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Faits du profil transmis au redacteur (IA ou modeles) : uniquement les elements CONFIRMES, sans telephone,
 * adresse ni e-mail. Les documents (CV, diplomes, releves) ne sont jamais transmis.
 */
public final class CandidateFacts {
    private CandidateFacts() {}

    public static String json(ProfileData p) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("fullName", p.fullName());
        if (p.headline() != null) f.put("headline", p.headline());
        if (p.city() != null || p.country() != null) f.put("residence", join(p.city(), p.country()));
        f.put("skills", p.confirmedSkills().stream().map(s -> map("name", s.name(), "level", s.level())).toList());
        f.put("languages", p.confirmedLanguages().stream().map(l -> map("language", l.name() != null ? l.name() : l.code(),
                "level", l.level(), "certified", l.certified())).toList());
        f.put("experiences", p.experiences().stream().filter(e -> e.status() == FactStatus.CONFIRMED)
                .map(e -> map("title", e.title(), "company", e.company(), "location", e.location(), "start", e.startDate(),
                        "end", e.endDate() == null ? "en cours" : e.endDate(), "description", e.description())).toList());
        f.put("education", p.education().stream().filter(e -> e.status() == FactStatus.CONFIRMED)
                .map(e -> map("degree", e.degree(), "field", e.field(), "school", e.school(), "year", e.year())).toList());
        if (p.confirmedExperienceYears() != null) f.put("yearsOfExperience", p.confirmedExperienceYears());
        if (p.availability() != null && p.availability().status() == FactStatus.CONFIRMED) {
            f.put("availability", map("date", p.availability().date() == null ? null : p.availability().date().toString(),
                    "noticeWeeks", p.availability().noticeWeeks()));
        }
        List<String> authorized = new ArrayList<>();
        p.workAuthorizations().stream().filter(w -> w.status() == WorkAuthStatus.AUTHORIZED).forEach(w -> authorized.add(w.country()));
        if (!authorized.isEmpty()) f.put("authorizedToWorkIn", authorized);
        if (p.salaryExpectation() != null && p.salaryExpectation().status() == FactStatus.CONFIRMED && p.salaryExpectation().min() != null) {
            f.put("salaryExpectation", map("min", p.salaryExpectation().min(), "currency", p.salaryExpectation().currency()));
        }
        return Json.write(f);
    }

    private static String join(String a, String b) {
        return a == null ? b : b == null ? a : a + ", " + b;
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) if (kv[i + 1] != null) m.put((String) kv[i], kv[i + 1]);
        return m;
    }
}
