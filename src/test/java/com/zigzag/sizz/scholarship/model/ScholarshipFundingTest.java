package com.zigzag.sizz.scholarship.model;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import com.zigzag.sizz.user.model.User;
import org.junit.jupiter.api.Test;

class ScholarshipFundingTest {
    @Test
    void grantSnapshotsCategoryAndCommitsMonthlyAmountAcrossCallDuration() {
        var period = new ScholarshipPeriod("P", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30));
        var category = new ScholarshipCategory("B", "Categoría B", new BigDecimal("2500.00"), new BigDecimal("60"));
        var call = new ScholarshipCall(period, "Call", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1),
                6, new BigDecimal("100000"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
        var user = new User("u@test", "A", "B", "hash", null, Instant.now());
        var grant = new ScholarshipGrant(call, user, category, user);

        category.update("B", "Nombre actualizado", new BigDecimal("3000"), new BigDecimal("64"));

        assertEquals(new BigDecimal("2500.00"), grant.getMonthlyAmountSnapshot());
        assertEquals(new BigDecimal("60"), grant.getMonthlyHoursSnapshot());
        assertEquals(new BigDecimal("15000.00"), grant.getCommittedAmount());
    }

    @Test
    void correctionsCannotReduceCommittedBudgetOrSaveInvalidDates() {
        var period = new ScholarshipPeriod("P", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30));
        var category = new ScholarshipCategory("A", "A", BigDecimal.TEN, BigDecimal.TEN);
        var call = new ScholarshipCall(period, "Call", period.getStartDate(), period.getEndDate(), 6,
                new BigDecimal("100"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
        call.reserve(new BigDecimal("80"));
        assertThrows(IllegalArgumentException.class, () -> call.updateGeneral("Call", call.getOpensOn(), call.getClosesOn(), 6, new BigDecimal("79")));
        assertThrows(IllegalArgumentException.class, () -> call.updateGeneral("Call", call.getClosesOn(), call.getOpensOn(), 6, new BigDecimal("100")));
        assertEquals(new BigDecimal("100"), call.getTotalBudget());
        assertEquals(new BigDecimal("80"), call.getCommittedBudget());
    }

    @Test
    void callCannotReserveMoreThanItsAvailableBudget() {
        var period = new ScholarshipPeriod("P", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30));
        var category = new ScholarshipCategory("A", "A", BigDecimal.TEN, BigDecimal.TEN);
        var call = new ScholarshipCall(period, "Call", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1),
                6, new BigDecimal("100"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));

        call.reserve(new BigDecimal("80"));
        assertEquals(new BigDecimal("20"), call.availableBudget());
        assertThrows(IllegalArgumentException.class, () -> call.reserve(new BigDecimal("20.01")));
        assertEquals(new BigDecimal("80"), call.getCommittedBudget());
    }
}
