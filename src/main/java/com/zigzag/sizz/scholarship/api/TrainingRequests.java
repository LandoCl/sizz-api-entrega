package com.zigzag.sizz.scholarship.api;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class TrainingRequests {
    private TrainingRequests() {}
    public record Session(@NotBlank @Size(max = 160) String name,
                          @NotNull @DecimalMin("0.001") @DecimalMax("100.000") BigDecimal weight) {}
}
