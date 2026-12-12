package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import com.zigzag.sizz.scholarship.api.ScholarshipRequests;
import com.zigzag.sizz.scholarship.model.*;
import com.zigzag.sizz.scholarship.repository.*;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ScholarshipServiceAwardTest {
    @Test
    void awardRequiresClosedCallAndRankedValidatedApplicantAndReservesFullDuration() {
        var f = fixture(new BigDecimal("20000"));
        when(f.calls.findByIdForUpdate(f.call.getId())).thenReturn(Optional.of(f.call));
        when(f.users.findById(f.student.getId())).thenReturn(Optional.of(f.student));
        when(f.users.findById(f.admin.getId())).thenReturn(Optional.of(f.admin));
        when(f.applications.existsByStudentIdAndCallIdAndStatus(f.student.getId(), f.call.getId(), ApplicationStatus.VALIDATED)).thenReturn(true);
        when(f.merit.isRankedApplicant(f.call.getId(), f.student.getId())).thenReturn(true);
        when(f.grants.existsByStudentIdAndPeriodId(f.student.getId(), f.period.getId())).thenReturn(false);
        when(f.grants.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var grant = f.service.award(f.call.getId(), new ScholarshipRequests.Grant(f.student.getId(), f.category.getId()), f.admin.getId());

        assertEquals(new BigDecimal("15000"), grant.committedAmount());
        assertEquals(new BigDecimal("15000"), f.call.getCommittedBudget());
    }

    @Test
    void rejectsAwardThatWouldExceedBudgetWithoutReservingAnything() {
        var f = fixture(new BigDecimal("14999.99"));
        when(f.calls.findByIdForUpdate(f.call.getId())).thenReturn(Optional.of(f.call));
        when(f.users.findById(f.student.getId())).thenReturn(Optional.of(f.student));
        when(f.users.findById(f.admin.getId())).thenReturn(Optional.of(f.admin));
        when(f.applications.existsByStudentIdAndCallIdAndStatus(f.student.getId(), f.call.getId(), ApplicationStatus.VALIDATED)).thenReturn(true);
        when(f.merit.isRankedApplicant(f.call.getId(), f.student.getId())).thenReturn(true);
        when(f.grants.existsByStudentIdAndPeriodId(f.student.getId(), f.period.getId())).thenReturn(false);

        var error = assertThrows(ResponseStatusException.class, () -> f.service.award(f.call.getId(),
                new ScholarshipRequests.Grant(f.student.getId(), f.category.getId()), f.admin.getId()));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(BigDecimal.ZERO, f.call.getCommittedBudget());
        verify(f.grants, never()).saveAndFlush(any());
    }

    @Test
    void rejectsApplicantWhoHasNotCompletedTheMeritRequirements() {
        var f = fixture(new BigDecimal("20000"));
        when(f.calls.findByIdForUpdate(f.call.getId())).thenReturn(Optional.of(f.call));
        when(f.users.findById(f.student.getId())).thenReturn(Optional.of(f.student));
        when(f.users.findById(f.admin.getId())).thenReturn(Optional.of(f.admin));
        when(f.applications.existsByStudentIdAndCallIdAndStatus(f.student.getId(), f.call.getId(), ApplicationStatus.VALIDATED)).thenReturn(true);
        when(f.merit.isRankedApplicant(f.call.getId(), f.student.getId())).thenReturn(false);

        var error = assertThrows(ResponseStatusException.class, () -> f.service.award(f.call.getId(),
                new ScholarshipRequests.Grant(f.student.getId(), f.category.getId()), f.admin.getId()));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(f.grants, never()).saveAndFlush(any());
    }

    private static Fixture fixture(BigDecimal budget) {
        var periods = mock(ScholarshipPeriodRepository.class);
        var categories = mock(ScholarshipCategoryRepository.class);
        var calls = mock(ScholarshipCallRepository.class);
        var grants = mock(ScholarshipGrantRepository.class);
        var users = mock(UserRepository.class);
        var forms = mock(ScholarshipCallFormRepository.class);
        var applications = mock(ScholarshipApplicationRepository.class);
        var merit = mock(ScholarshipMeritService.class);
        var service = new ScholarshipService(periods, categories, calls, grants, users, forms, applications,
                mock(ScholarshipTrainingService.class), merit);
        var period = new ScholarshipPeriod("P", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30));
        var category = new ScholarshipCategory("A", "A", new BigDecimal("2500"), new BigDecimal("60"));
        var call = new ScholarshipCall(period, "Call", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1),
                6, budget, Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
        call.changeStatus(CallStatus.CLOSED);
        var student = new User("student@test", "Student", "One", "hash", null, Instant.now());
        var admin = new User("admin@test", "Admin", "One", "hash", null, Instant.now());
        return new Fixture(service, calls, grants, users, applications, merit, period, call, category, student, admin);
    }

    private record Fixture(ScholarshipService service, ScholarshipCallRepository calls, ScholarshipGrantRepository grants,
            UserRepository users, ScholarshipApplicationRepository applications, ScholarshipMeritService merit,
            ScholarshipPeriod period, ScholarshipCall call, ScholarshipCategory category, User student, User admin) {}
}
