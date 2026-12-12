package com.zigzag.sizz.scholarship.api;

import java.util.Map;

import jakarta.validation.constraints.NotNull;

public final class EvaluationRequests {
    private EvaluationRequests() {}
    public record Exam(@NotNull Map<String, Object> answers) {}
}
