package com.zigzag.sizz.scholarship.api;

import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public final class ApplicationRequests {
    private ApplicationRequests() {}
    public record Create(@NotNull UUID callId) {}
    public record Answers(@NotNull Map<String, Object> answers) {}
}
