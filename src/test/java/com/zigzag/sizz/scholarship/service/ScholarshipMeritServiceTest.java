package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import com.zigzag.sizz.scholarship.model.*;
import com.zigzag.sizz.scholarship.repository.*;
import com.zigzag.sizz.user.model.User;
import org.junit.jupiter.api.Test;

class ScholarshipMeritServiceTest {
    @Test
    void combinesExamAndAttendanceAndKeepsZeroScoreApplicantsRanked() {
        var callRepo = mock(ScholarshipCallRepository.class);
        var applicationRepo = mock(ScholarshipApplicationRepository.class);
        var assignmentRepo = mock(ScholarshipCallFormRepository.class);
        var attemptRepo = mock(ScholarshipExamAttemptRepository.class);
        var sessionRepo = mock(ScholarshipTrainingSessionRepository.class);
        var attendanceRepo = mock(ScholarshipTrainingAttendanceRepository.class);
        var grantRepo = mock(ScholarshipGrantRepository.class);
        var service = new ScholarshipMeritService(callRepo, applicationRepo, assignmentRepo, attemptRepo,
                sessionRepo, attendanceRepo, grantRepo);

        var period = new ScholarshipPeriod("P", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30));
        var category = new ScholarshipCategory("A", "A", BigDecimal.TEN, BigDecimal.TEN);
        var call = new ScholarshipCall(period, "Call", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1),
                6, new BigDecimal("10000"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
        var student = new User("s@test", "Guía", "Zigzag", "hash", null, Instant.now());
        var form = new ScholarshipDynamicForm("Examen", FormPurpose.EXAM, student, Instant.now());
        var version = new ScholarshipFormVersion(form, 1, Instant.now());
        form.addVersion(version);
        var application = new ScholarshipApplication(student, call, ApplicationType.NEW_ENTRY, version);
        application.submit();
        application.updateReviewStatus(ApplicationStatus.VALIDATED);
        var attempt = new ScholarshipExamAttempt(application, version, new BigDecimal("80"));
        var examAssignment = new ScholarshipCallForm(call, version, null);
        var session = new ScholarshipTrainingSession(call, "Sala", new BigDecimal("60"));
        var presence = new ScholarshipTrainingAttendance(session, student, student);

        when(callRepo.findById(call.getId())).thenReturn(Optional.of(call));
        when(assignmentRepo.findAllByCallIdAndApplicationTypeIsNull(call.getId())).thenReturn(List.of(examAssignment));
        when(sessionRepo.findAllByCallIdOrderByName(call.getId())).thenReturn(List.of(session, new ScholarshipTrainingSession(call, "Otra sala", new BigDecimal("40"))));
        when(attendanceRepo.findAllBySessionCallId(call.getId())).thenReturn(List.of(presence));
        when(attemptRepo.findAllByApplicationCallId(call.getId())).thenReturn(List.of(attempt));
        when(applicationRepo.findAllByCallIdOrderByCreatedAtAsc(call.getId())).thenReturn(List.of(application));
        when(grantRepo.existsByStudentIdAndPeriodId(student.getId(), period.getId())).thenReturn(false);

        var merit = service.list(call.getId());

        assertEquals(1, merit.applicants().size());
        assertEquals(1, merit.applicants().getFirst().rank());
        assertEquals(new BigDecimal("80.00"), merit.applicants().getFirst().examPercent());
        assertEquals(new BigDecimal("60"), merit.applicants().getFirst().attendancePercent());
        assertEquals(new BigDecimal("74.00"), merit.applicants().getFirst().finalPercent());
    }
}
