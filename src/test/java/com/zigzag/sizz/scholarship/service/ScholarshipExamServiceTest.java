package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import com.zigzag.sizz.scholarship.api.EvaluationRequests;
import com.zigzag.sizz.scholarship.model.*;
import com.zigzag.sizz.scholarship.repository.*;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

class ScholarshipExamServiceTest {
    private final ScholarshipApplicationRepository applications = mock(ScholarshipApplicationRepository.class);
    private final ScholarshipCallFormRepository assignments = mock(ScholarshipCallFormRepository.class);
    private final ScholarshipExamAttemptRepository attempts = mock(ScholarshipExamAttemptRepository.class);
    private final ScholarshipExamAnswerRepository answers = mock(ScholarshipExamAnswerRepository.class);
    private final ScholarshipExamService service = new ScholarshipExamService(applications, assignments, attempts,
            answers, mock(ScholarshipApplicationService.class), JsonMapper.builder().build());
    private final Fixture fixture = fixture();

    @Test
    void refusesExamUntilDocumentationIsValidated() {
        var pending = mock(ScholarshipApplication.class);
        when(pending.getStatus()).thenReturn(ApplicationStatus.SUBMITTED);
        when(applications.findByIdAndStudentId(fixture.application.getId(), fixture.student.getId())).thenReturn(Optional.of(pending));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> service.submit(fixture.application.getId(),
                fixture.version.getId(), new EvaluationRequests.Exam(Map.of("answer", "A")), fixture.student.getId())).getStatusCode());
        verifyNoInteractions(assignments, attempts, answers);
    }

    @Test
    void gradesAutomaticallyAndDoesNotExposeAnswerKeyToStudent() {
        when(applications.findByIdAndStudentId(fixture.application.getId(), fixture.student.getId())).thenReturn(Optional.of(fixture.application));
        when(assignments.findAllByCallIdAndApplicationTypeIsNull(fixture.call.getId())).thenReturn(List.of(fixture.assignment));
        when(attempts.findByApplicationIdAndFormVersionId(fixture.application.getId(), fixture.version.getId())).thenReturn(Optional.empty());
        when(attempts.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.submit(fixture.application.getId(), fixture.version.getId(),
                new EvaluationRequests.Exam(Map.of("answer", "A")), fixture.student.getId());

        assertEquals(new BigDecimal("100.00"), result.scorePercent());
        assertNull(result.form().fields().getFirst().correctAnswer());
        verify(answers).save(any());
    }

    @Test
    void blocksAnExamAttemptAlreadySubmitted() {
        when(applications.findByIdAndStudentId(fixture.application.getId(), fixture.student.getId())).thenReturn(Optional.of(fixture.application));
        when(assignments.findAllByCallIdAndApplicationTypeIsNull(fixture.call.getId())).thenReturn(List.of(fixture.assignment));
        when(attempts.findByApplicationIdAndFormVersionId(fixture.application.getId(), fixture.version.getId()))
                .thenReturn(Optional.of(new ScholarshipExamAttempt(fixture.application, fixture.version, BigDecimal.TEN)));

        var error = assertThrows(ResponseStatusException.class, () -> service.submit(fixture.application.getId(),
                fixture.version.getId(), new EvaluationRequests.Exam(Map.of("answer", "A")), fixture.student.getId()));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(attempts, never()).saveAndFlush(any());
    }

    @Test
    void refusesSubmissionWhenStudentDoesNotOwnApplication() {
        when(applications.findByIdAndStudentId(fixture.application.getId(), fixture.student.getId())).thenReturn(Optional.empty());

        var error = assertThrows(ResponseStatusException.class, () -> service.submit(fixture.application.getId(),
                fixture.version.getId(), new EvaluationRequests.Exam(Map.of("answer", "A")), fixture.student.getId()));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    private static Fixture fixture() {
        var period = new ScholarshipPeriod("P", LocalDate.now().minusDays(1), LocalDate.now().plusDays(180));
        var category = new ScholarshipCategory("A", "A", BigDecimal.TEN, BigDecimal.TEN);
        var call = new ScholarshipCall(period, "Call", LocalDate.now().minusDays(1), LocalDate.now().plusDays(30),
                6, new BigDecimal("10000"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
        var student = new User("s@test", "Estudiante", "Prueba", "hash", null, Instant.now());
        var form = new ScholarshipDynamicForm("Examen", FormPurpose.EXAM, student, Instant.now());
        var version = new ScholarshipFormVersion(form, 1, Instant.now());
        version.addField(new ScholarshipFormField(version, "answer", "Respuesta", null, FormFieldType.SINGLE_SELECT,
                true, 0, null, null, null, null, null, List.of(), "\"A\"", BigDecimal.ONE,
                List.of(new ScholarshipFormField.FieldOption("A", "Opción A"), new ScholarshipFormField.FieldOption("B", "Opción B"))));
        form.addVersion(version);
        var application = new ScholarshipApplication(student, call, ApplicationType.NEW_ENTRY, version);
        application.updateReviewStatus(ApplicationStatus.VALIDATED);
        return new Fixture(call, student, version, application, new ScholarshipCallForm(call, version, null));
    }

    private record Fixture(ScholarshipCall call, User student, ScholarshipFormVersion version,
                           ScholarshipApplication application, ScholarshipCallForm assignment) {}
}
