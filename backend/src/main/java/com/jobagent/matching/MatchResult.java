package com.jobagent.matching;

import java.util.List;

public record MatchResult(int score, Decision decision, Eligibility eligibility, List<Criterion> criteria,
                          List<String> blockers, List<String> unknowns, String modelVersion) {}
