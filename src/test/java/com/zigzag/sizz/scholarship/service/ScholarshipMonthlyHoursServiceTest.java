package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import com.zigzag.sizz.scholarship.model.*;
import com.zigzag.sizz.scholarship.repository.ScholarshipGrantRepository;
import com.zigzag.sizz.scholarship.repository.ScholarshipMonthlyHoursRepository;
import com.zigzag.sizz.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ScholarshipMonthlyHoursServiceTest {
    @Test
    void administratorCanTransferOnlyActualMonthlyExcessAndItCountsNextMonth() {
        var f = fixture();
        var source = new ScholarshipMonthlyHours(f.grant, 1);
        source.recordClockHours(new BigDecimal("65"));
        var target = new ScholarshipMonthlyHours(f.grant, 2);
        target.recordClockHours(new BigDecimal("50"));
        when(f.months.findForUpdate(f.grant.getId(), 1)).thenReturn(Optional.of(source));
        when(f.months.findForUpdate(f.grant.getId(), 2)).thenReturn(Optional.of(target));
        when(f.months.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = f.service.transferExcess(f.grant.getId(), 1, new BigDecimal("5"));

        assertEquals(new BigDecimal("5"), source.getCarriedOutHours());
        assertEquals(new BigDecimal("5"), result.carriedInHours());
        assertEquals(new BigDecimal("55"), result.creditedHours());
        assertTrue(result.eligible());
        assertEquals(new BigDecimal("2291.67"), result.estimatedAmount());
    }

    @Test
    void doesNotAllowShortfallOrPreviouslyTransferredHoursToBeCarried() {
        var f = fixture();
        var source = new ScholarshipMonthlyHours(f.grant, 1);
        source.recordClockHours(new BigDecimal("59"));
        when(f.months.findForUpdate(f.grant.getId(), 1)).thenReturn(Optional.of(source));

        var error = assertThrows(ResponseStatusException.class,
                () -> f.service.transferExcess(f.grant.getId(), 1, BigDecimal.ONE));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(f.months, never()).save(any());
    }

    @Test
    void cannotCorrectClockHoursBelowAnAlreadyTransferredSurplus() {
        var f = fixture();
        var source = new ScholarshipMonthlyHours(f.grant, 1);
        source.recordClockHours(new BigDecimal("65"));
        source.addCarriedOutHours(new BigDecimal("5"));
        when(f.months.findForUpdate(f.grant.getId(), 1)).thenReturn(Optional.of(source));

        var error = assertThrows(ResponseStatusException.class,
                () -> f.service.recordClockHours(f.grant.getId(), 1, new BigDecimal("64")));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(new BigDecimal("65"), source.getClockHours());
        verify(f.months, never()).save(any());
    }

    @Test
    void canRecordPartialDailyTotalsBeforeTheMonthlyMinimumIsReached() {
        var f = fixture();
        var entry = new ScholarshipMonthlyHours(f.grant, 1);
        when(f.months.findForUpdate(f.grant.getId(), 1)).thenReturn(Optional.of(entry));
        when(f.months.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = f.service.recordClockHours(f.grant.getId(), 1, new BigDecimal("8.00"));

        assertEquals(new BigDecimal("8.00"), result.clockHours());
        assertFalse(result.eligible());
    }

    @Test
    void lastMonthHasNoTransferDestination() {
        var f = fixture();
        var error = assertThrows(ResponseStatusException.class,
                () -> f.service.transferExcess(f.grant.getId(), 6, BigDecimal.ONE));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void studentCanOnlyReadTheirOwnMonthlyHours() {
        var f = fixture();
        when(f.months.findAllByGrantIdOrderByMonthNumber(f.grant.getId())).thenReturn(java.util.List.of());

        var result = f.service.listForStudent(f.grant.getId(), f.grant.getStudentId());

        assertEquals(6, result.size());
        assertEquals(new BigDecimal("60"), result.getFirst().remainingHours());
        assertFalse(result.getFirst().eligible());
        var error = assertThrows(ResponseStatusException.class,
                () -> f.service.listForStudent(f.grant.getId(), UUID.randomUUID()));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    private static Fixture fixture() {
        var grants = mock(ScholarshipGrantRepository.class);
        var months = mock(ScholarshipMonthlyHoursRepository.class);
        var service = new ScholarshipMonthlyHoursService(grants, months);
        var period = new ScholarshipPeriod("P", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30));
        var category = new ScholarshipCategory("A", "A", new BigDecimal("2500"), new BigDecimal("60"));
        var call = new ScholarshipCall(period, "Call", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1),
                6, new BigDecimal("100000"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
        var user = new User("student@test", "A", "B", "hash", null, java.time.Instant.now());
        var grant = new ScholarshipGrant(call, user, category, user);
        when(grants.findByIdForUpdate(grant.getId())).thenReturn(Optional.of(grant));
        when(grants.findById(grant.getId())).thenReturn(Optional.of(grant));
        return new Fixture(service, months, grant);
    }

    private record Fixture(ScholarshipMonthlyHoursService service, ScholarshipMonthlyHoursRepository months,
                           ScholarshipGrant grant) {}
}
