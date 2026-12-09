package com.jobagent.ai;

public record LlmResult(GeneratedDraft draft, String modelVersion, long inputTokens, long outputTokens) {}
