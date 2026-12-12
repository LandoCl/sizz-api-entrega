package com.zigzag.sizz.scholarship.api;

import com.zigzag.sizz.scholarship.model.ApplicationFileStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApplicationReviewRequest(@NotNull ApplicationFileStatus status, @Size(max = 1000) String comment) {}
