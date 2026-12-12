package com.zigzag.sizz.scholarship.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import com.zigzag.sizz.scholarship.model.FormFieldType;
import org.junit.jupiter.api.Test;

class ExamScoringTest {
    @Test
    void gradesAnswersAndNormalizesWeightedScore() {
        assertThat(ExamScoring.matches(FormFieldType.MULTI_SELECT, List.of("air", "water"), List.of("water", "air"))).isTrue();
        assertThat(ExamScoring.matches(FormFieldType.MULTI_SELECT, List.of("air"), List.of("water", "air"))).isFalse();
        assertThat(ExamScoring.matches(FormFieldType.NUMBER, 8, new BigDecimal("8.00"))).isTrue();
        assertThat(ExamScoring.matches(FormFieldType.SHORT_TEXT, " Solar ", "solar")).isTrue();
        assertThat(ExamScoring.percentage(new BigDecimal("2"), new BigDecimal("3")))
                .isEqualByComparingTo("66.67");
    }
}
