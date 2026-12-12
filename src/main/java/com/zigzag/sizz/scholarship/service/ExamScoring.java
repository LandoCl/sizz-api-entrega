package com.zigzag.sizz.scholarship.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;

import com.zigzag.sizz.scholarship.model.FormFieldType;

public final class ExamScoring {
    private ExamScoring() {}

    public static BigDecimal percentage(BigDecimal earned, BigDecimal total) {
        return earned.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP);
    }

    public static boolean matches(FormFieldType type, Object answer, Object expected) {
        if (answer == null || expected == null) return false;
        return switch (type) {
            case SHORT_TEXT, PHONE, EMAIL -> answer.toString().trim().equalsIgnoreCase(expected.toString().trim());
            case NUMBER -> new BigDecimal(answer.toString()).compareTo(new BigDecimal(expected.toString())) == 0;
            case DATE, TIME, SINGLE_SELECT -> answer.toString().equals(expected.toString());
            case YES_NO -> answer.equals(expected);
            case MULTI_SELECT -> answer instanceof List<?> actual && expected instanceof List<?> wanted
                    && actual.size() == new HashSet<>(actual).size() && new HashSet<>(actual).equals(new HashSet<>(wanted));
            default -> false;
        };
    }
}
