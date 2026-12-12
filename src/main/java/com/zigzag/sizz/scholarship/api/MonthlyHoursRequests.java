package com.zigzag.sizz.scholarship.api;

import java.math.BigDecimal;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public final class MonthlyHoursRequests {
    private MonthlyHoursRequests() {}
    public record Hours(@NotNull @DecimalMin("0.00") BigDecimal hours) {}
}
