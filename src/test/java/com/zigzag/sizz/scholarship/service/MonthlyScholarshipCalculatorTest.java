package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MonthlyScholarshipCalculatorTest {
    @Test
    void belowEightyPercentGetsNoPaymentAndNoShortfallCarry() {
        var result = MonthlyScholarshipCalculator.calculate(bd("60"), bd("3000"), bd("47.99"));

        assertFalse(result.eligible());
        assertEquals(bd("0"), result.payableHours());
        assertEquals(bd("0.00"), result.estimatedAmount());
        assertEquals(bd("0"), result.excessHours());
    }

    @Test
    void paysProportionallyOnceMinimumIsReached() {
        var result = MonthlyScholarshipCalculator.calculate(bd("60"), bd("3000"), bd("48"));

        assertTrue(result.eligible());
        assertEquals(bd("48"), result.payableHours());
        assertEquals(bd("2400.00"), result.estimatedAmount());
    }

    @Test
    void capsPaymentAtCategoryLimitAndReportsExcessForAdminDecision() {
        var result = MonthlyScholarshipCalculator.calculate(bd("60"), bd("3000"), bd("67.5"));

        assertEquals(bd("60"), result.payableHours());
        assertEquals(bd("3000.00"), result.estimatedAmount());
        assertEquals(bd("7.5"), result.excessHours());
    }

    @Test
    void rejectsInvalidCategoryOrHours() {
        assertThrows(IllegalArgumentException.class,
                () -> MonthlyScholarshipCalculator.calculate(bd("0"), bd("3000"), bd("48")));
        assertThrows(IllegalArgumentException.class,
                () -> MonthlyScholarshipCalculator.calculate(bd("60"), bd("3000"), bd("-1")));
    }

    private static BigDecimal bd(String value) { return new BigDecimal(value); }
}
