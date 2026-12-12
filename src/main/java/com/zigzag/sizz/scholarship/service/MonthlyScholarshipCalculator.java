package com.zigzag.sizz.scholarship.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MonthlyScholarshipCalculator {
    private static final BigDecimal MINIMUM_RATIO = new BigDecimal("0.80");

    private MonthlyScholarshipCalculator() {}

    public static Estimate calculate(BigDecimal monthlyHours, BigDecimal monthlyAmount, BigDecimal workedHours) {
        if (monthlyHours == null || monthlyAmount == null || workedHours == null
                || monthlyHours.signum() <= 0 || monthlyAmount.signum() < 0 || workedHours.signum() < 0) {
            throw new IllegalArgumentException("Las horas mensuales deben ser positivas y las demás cantidades no negativas");
        }

        var minimumHours = monthlyHours.multiply(MINIMUM_RATIO);
        var eligible = workedHours.compareTo(minimumHours) >= 0;
        var payableHours = eligible ? workedHours.min(monthlyHours) : BigDecimal.ZERO;
        var estimatedAmount = monthlyAmount.multiply(payableHours)
                .divide(monthlyHours, 2, RoundingMode.HALF_UP);
        var excessHours = workedHours.subtract(monthlyHours).max(BigDecimal.ZERO);
        return new Estimate(minimumHours, eligible, payableHours, estimatedAmount, excessHours);
    }

    public record Estimate(BigDecimal minimumHours, boolean eligible, BigDecimal payableHours,
                           BigDecimal estimatedAmount, BigDecimal excessHours) {}
}
