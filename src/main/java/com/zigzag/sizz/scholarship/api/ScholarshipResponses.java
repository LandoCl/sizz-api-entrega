package com.zigzag.sizz.scholarship.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ScholarshipCall;
import com.zigzag.sizz.scholarship.model.ScholarshipCategory;
import com.zigzag.sizz.scholarship.model.ScholarshipGrant;
import com.zigzag.sizz.scholarship.model.ScholarshipPeriod;
import io.swagger.v3.oas.annotations.media.Schema;

public final class ScholarshipResponses {
    private ScholarshipResponses() {}

    @Schema(name = "PeriodResponse")
    public record Period(UUID id, String name, LocalDate startDate, LocalDate endDate, boolean active) {
        public static Period from(ScholarshipPeriod p) {
            return new Period(p.getId(), p.getName(), p.getStartDate(), p.getEndDate(), p.isActive());
        }
    }

    @Schema(name = "CategoryResponse")
    public record Category(UUID id, String code, String name, BigDecimal monthlyAmount,
                           BigDecimal monthlyHours, boolean active) {
        public static Category from(ScholarshipCategory c) {
            return new Category(c.getId(), c.getCode(), c.getName(), c.getMonthlyAmount(), c.getMonthlyHours(), c.isActive());
        }
    }

    @Schema(name = "CallResponse")
    public record Call(UUID id, UUID periodId, String name, LocalDate opensOn, LocalDate closesOn,
                       int durationMonths, BigDecimal totalBudget, BigDecimal committedBudget,
                       BigDecimal availableBudget, String status, Set<String> applicationTypes,
                       Set<Category> categories) {
        public static Call from(ScholarshipCall c) {
            return new Call(c.getId(), c.getPeriod().getId(), c.getName(), c.getOpensOn(), c.getClosesOn(),
                    c.getDurationMonths(), c.getTotalBudget(), c.getCommittedBudget(), c.availableBudget(),
                    c.getStatus().name(), c.getApplicationTypes().stream().map(Enum::name).collect(java.util.stream.Collectors.toSet()),
                    c.getCategories().stream().map(Category::from).collect(java.util.stream.Collectors.toSet()));
        }
    }

    @Schema(name = "GrantResponse")
    public record Grant(UUID id, UUID callId, UUID studentId, String categoryCode, String categoryName,
                        BigDecimal monthlyAmount, BigDecimal monthlyHours, int durationMonths,
                        BigDecimal committedAmount, Instant awardedAt) {
        public static Grant from(ScholarshipGrant g) {
            return new Grant(g.getId(), g.getCallId(), g.getStudentId(), g.getCategoryCodeSnapshot(),
                    g.getCategoryNameSnapshot(), g.getMonthlyAmountSnapshot(), g.getMonthlyHoursSnapshot(),
                    g.getDurationMonths(), g.getCommittedAmount(), g.getAwardedAt());
        }
    }

    @Schema(name = "MonthlyScholarshipEstimate")
    public record MonthlyEstimate(UUID grantId, int monthNumber, BigDecimal workedHours, BigDecimal minimumHours,
                                  boolean eligible, BigDecimal payableHours, BigDecimal estimatedAmount,
                                  BigDecimal excessHours) {}

    @Schema(name = "MonthlyHoursResponse")
    public record MonthlyHours(UUID grantId, int monthNumber, BigDecimal monthlyHours, BigDecimal minimumHours,
                               BigDecimal clockHours, BigDecimal extraHours, BigDecimal carriedInHours,
                               BigDecimal creditedHours, BigDecimal remainingHours, boolean eligible, BigDecimal payableHours,
                               BigDecimal estimatedAmount, BigDecimal excessHours, BigDecimal carryableExcessHours,
                               BigDecimal carriedOutHours) {}
}
