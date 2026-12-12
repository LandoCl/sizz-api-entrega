package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import com.zigzag.sizz.scholarship.api.DynamicFormRequests;
import com.zigzag.sizz.scholarship.api.ScholarshipRequests;
import com.zigzag.sizz.scholarship.model.*;
import com.zigzag.sizz.scholarship.repository.*;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

class ScholarshipCallWorkflowTest {
    private final ScholarshipCallRepository calls = mock(ScholarshipCallRepository.class);
    private final ScholarshipCallFormRepository assignments = mock(ScholarshipCallFormRepository.class);
    private final ScholarshipFormVersionRepository versions = mock(ScholarshipFormVersionRepository.class);
    private final ScholarshipGrantRepository grants = mock(ScholarshipGrantRepository.class);
    private final ScholarshipTrainingService training = mock(ScholarshipTrainingService.class);
    private final ScholarshipPeriodRepository periods = mock(ScholarshipPeriodRepository.class);
    private final ScholarshipDynamicFormRepository formRepository = mock(ScholarshipDynamicFormRepository.class);
    private final ScholarshipCategoryRepository categories = mock(ScholarshipCategoryRepository.class);
    private final ScholarshipService service = new ScholarshipService(periods,
            categories, calls, grants, mock(UserRepository.class), assignments,
            mock(ScholarshipApplicationRepository.class), training, mock(ScholarshipMeritService.class));
    private final DynamicFormService forms = new DynamicFormService(formRepository,
            versions, assignments, calls, mock(UserRepository.class), JsonMapper.builder().build(), grants);

    @Test
    void disablingFormsPreservesVersionsAndAssignmentsButBlocksNewAssignments() {
        for (var purpose : FormPurpose.values()) {
            var version = version(purpose);
            var form = version.getForm();
            form.addVersion(version);
            var call = call();
            when(formRepository.findById(form.getId())).thenReturn(Optional.of(form));
            when(formRepository.save(form)).thenReturn(form);
            var disabled = forms.setActive(form.getId(), false);
            assertFalse(disabled.active());
            assertEquals(1, disabled.versions().size());
            when(calls.findByIdForUpdate(call.getId())).thenReturn(Optional.of(call));
            when(versions.findById(version.getId())).thenReturn(Optional.of(version));
            assertThrows(ResponseStatusException.class, () -> forms.assign(call.getId(),
                    new DynamicFormRequests.Assign(version.getId(), purpose == FormPurpose.APPLICATION ? ApplicationType.NEW_ENTRY : null)));
            assertTrue(forms.setActive(form.getId(), true).active());
            assertEquals(1, form.getVersions().size());
        }
        verifyNoInteractions(assignments);
    }

    @Test
    void disabledPeriodCannotBeUsedForNewCallsAndCanBeEnabledAgain() {
        var period = new ScholarshipPeriod("Periodo", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30));
        when(periods.findById(period.getId())).thenReturn(Optional.of(period));
        when(periods.save(period)).thenReturn(period);
        assertFalse(service.setPeriodActive(period.getId(), false).active());
        assertThrows(ResponseStatusException.class, () -> service.createCall(new ScholarshipRequests.Call(
                period.getId(), "Convocatoria", period.getStartDate(), period.getEndDate(), 6,
                BigDecimal.TEN, Set.of(ApplicationType.NEW_ENTRY), Set.of(java.util.UUID.randomUUID()))));
        verify(calls, never()).save(any());
        assertTrue(service.setPeriodActive(period.getId(), true).active());
        assertEquals("Periodo", period.getName());
    }

    @Test
    void pausedCallCanRemoveCategoriesAndModalitiesWithoutDeletingAssignments() {
        var call = call();
        var originalCategory = call.getCategories().iterator().next();
        var extra = new ScholarshipCategory("B", "B", BigDecimal.TEN, BigDecimal.TEN);
        call.updateConfiguration(Set.of(ApplicationType.NEW_ENTRY, ApplicationType.RENEWAL), Set.of(originalCategory, extra));
        call.changeStatus(CallStatus.OPEN);
        call.changeStatus(CallStatus.PAUSED);
        when(calls.findByIdForUpdate(call.getId())).thenReturn(Optional.of(call));
        when(categories.findAllById(Set.of(originalCategory.getId()))).thenReturn(List.of(originalCategory));
        var request = new ScholarshipRequests.UpdateCall(call.getName(), call.getOpensOn(), call.getClosesOn(),
                call.getDurationMonths(), call.getTotalBudget(), Set.of(ApplicationType.NEW_ENTRY), Set.of(originalCategory.getId()));
        service.updateCall(call.getId(), request);
        assertEquals(Set.of(ApplicationType.NEW_ENTRY), call.getApplicationTypes());
        assertEquals(Set.of(originalCategory), call.getCategories());
        assertEquals(CallStatus.PAUSED, call.getStatus());
        verifyNoInteractions(assignments);
        verifyNoInteractions(grants);
        var empty = new ScholarshipRequests.UpdateCall(call.getName(), call.getOpensOn(), call.getClosesOn(),
                call.getDurationMonths(), call.getTotalBudget(), Set.of(), Set.of(originalCategory.getId()));
        assertThrows(ResponseStatusException.class, () -> service.updateCall(call.getId(), empty));
        assertEquals(Set.of(ApplicationType.NEW_ENTRY), call.getApplicationTypes());
    }

    @Test
    void addedModalityRequiresAnAssignedFormBeforeResuming() {
        var call = call();
        call.changeStatus(CallStatus.OPEN);
        call.changeStatus(CallStatus.PAUSED);
        when(calls.findByIdForUpdate(call.getId())).thenReturn(Optional.of(call));
        var request = new ScholarshipRequests.UpdateCall(call.getName(), call.getOpensOn(), call.getClosesOn(),
                call.getDurationMonths(), call.getTotalBudget(), Set.of(ApplicationType.NEW_ENTRY, ApplicationType.RENEWAL), null);
        service.updateCall(call.getId(), request);
        var assigned = new ScholarshipCallForm(call, version(FormPurpose.APPLICATION), ApplicationType.NEW_ENTRY);
        when(assignments.findAllByCallId(call.getId())).thenReturn(List.of(assigned));
        assertThrows(ResponseStatusException.class, () -> service.changeCallStatus(call.getId(), new ScholarshipRequests.Status(CallStatus.OPEN)));
        var renewal = version(FormPurpose.APPLICATION);
        when(versions.findById(renewal.getId())).thenReturn(Optional.of(renewal));
        when(assignments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var result = forms.assign(call.getId(), new DynamicFormRequests.Assign(renewal.getId(), ApplicationType.RENEWAL));
        assertEquals(ApplicationType.RENEWAL, result.applicationType());
        when(assignments.findAllByCallId(call.getId())).thenReturn(List.of(assigned, new ScholarshipCallForm(call, renewal, ApplicationType.RENEWAL)));
        assertEquals("OPEN", service.changeCallStatus(call.getId(), new ScholarshipRequests.Status(CallStatus.OPEN)).status());
    }

    @Test
    void pausesCorrectsAndResumesWithoutReplacingAssignments() {
        var call = call();
        when(calls.findByIdForUpdate(call.getId())).thenReturn(Optional.of(call));
        when(assignments.findAllByCallId(call.getId())).thenReturn(List.of(new ScholarshipCallForm(call,
                version(FormPurpose.APPLICATION), ApplicationType.NEW_ENTRY)));
        service.changeCallStatus(call.getId(), new ScholarshipRequests.Status(CallStatus.OPEN));
        service.changeCallStatus(call.getId(), new ScholarshipRequests.Status(CallStatus.PAUSED));
        var correction = new ScholarshipRequests.UpdateCall("Corregida", call.getOpensOn(), call.getClosesOn().plusDays(7), 5, new BigDecimal("15000"), null, null);
        assertEquals("Corregida", service.updateCall(call.getId(), correction).name());
        assertEquals(CallStatus.PAUSED, call.getStatus());
        service.changeCallStatus(call.getId(), new ScholarshipRequests.Status(CallStatus.OPEN));
        assertThrows(ResponseStatusException.class, () -> service.updateCall(call.getId(), correction));
        service.changeCallStatus(call.getId(), new ScholarshipRequests.Status(CallStatus.CLOSED));
        assertThrows(ResponseStatusException.class, () -> service.changeCallStatus(call.getId(), new ScholarshipRequests.Status(CallStatus.OPEN)));
        assertThrows(ResponseStatusException.class, () -> service.changeCallStatus(call.getId(), new ScholarshipRequests.Status(CallStatus.PAUSED)));
        verify(assignments, never()).save(any());
        verifyNoInteractions(grants);
    }

    @Test
    void publishesWithApplicationFormsWithoutExamsOrTraining() {
        var call = call();
        when(calls.findByIdForUpdate(call.getId())).thenReturn(Optional.of(call));
        when(assignments.findAllByCallId(call.getId())).thenReturn(List.of(new ScholarshipCallForm(call,
                version(FormPurpose.APPLICATION), ApplicationType.NEW_ENTRY)));
        assertEquals("OPEN", service.changeCallStatus(call.getId(), new ScholarshipRequests.Status(CallStatus.OPEN)).status());
        verifyNoInteractions(training);
    }

    @Test
    void stillRequiresApplicationFormForEveryEnabledModality() {
        var call = call();
        when(calls.findByIdForUpdate(call.getId())).thenReturn(Optional.of(call));
        when(assignments.findAllByCallId(call.getId())).thenReturn(List.of());
        assertThrows(ResponseStatusException.class, () -> service.changeCallStatus(call.getId(), new ScholarshipRequests.Status(CallStatus.OPEN)));
        assertEquals(CallStatus.DRAFT, call.getStatus());
    }

    @Test
    void assignsExamsAfterPublicationOrClosingButKeepsApplicationFormsFrozen() {
        for (var status : List.of(CallStatus.OPEN, CallStatus.CLOSED)) {
            var call = call();
            call.changeStatus(status);
            var exam = version(FormPurpose.EXAM);
            when(calls.findByIdForUpdate(call.getId())).thenReturn(Optional.of(call));
            when(versions.findById(exam.getId())).thenReturn(Optional.of(exam));
            when(assignments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
            assertEquals(FormPurpose.EXAM, forms.assign(call.getId(), new DynamicFormRequests.Assign(exam.getId(), null)).purpose());
            var application = version(FormPurpose.APPLICATION);
            when(versions.findById(application.getId())).thenReturn(Optional.of(application));
            assertThrows(ResponseStatusException.class, () -> forms.assign(call.getId(),
                    new DynamicFormRequests.Assign(application.getId(), ApplicationType.NEW_ENTRY)));
        }
    }

    @Test
    void blocksNewExamsAfterAwardingAndStillRequiresAnswerKeys() {
        var call = call();
        call.changeStatus(CallStatus.CLOSED);
        var exam = version(FormPurpose.EXAM);
        when(calls.findByIdForUpdate(call.getId())).thenReturn(Optional.of(call));
        when(versions.findById(exam.getId())).thenReturn(Optional.of(exam));
        when(grants.existsByCallId(call.getId())).thenReturn(true);
        assertThrows(ResponseStatusException.class, () -> forms.assign(call.getId(), new DynamicFormRequests.Assign(exam.getId(), null)));
        when(grants.existsByCallId(call.getId())).thenReturn(false);
        var empty = new ScholarshipFormVersion(exam.getForm(), 2, Instant.now());
        when(versions.findById(empty.getId())).thenReturn(Optional.of(empty));
        assertThrows(ResponseStatusException.class, () -> forms.assign(call.getId(), new DynamicFormRequests.Assign(empty.getId(), null)));
        verify(assignments, never()).save(any());
    }

    @Test
    void noMeritRankingUntilExamsAndTrainingAreConfigured() {
        var call = call();
        when(calls.findById(call.getId())).thenReturn(Optional.of(call));
        var sessions = mock(ScholarshipTrainingSessionRepository.class);
        var applications = mock(ScholarshipApplicationRepository.class);
        var attempts = mock(ScholarshipExamAttemptRepository.class);
        var merit = new ScholarshipMeritService(calls, applications, assignments, attempts, sessions,
                mock(ScholarshipTrainingAttendanceRepository.class), grants);
        assertTrue(merit.list(call.getId()).applicants().isEmpty());
        when(assignments.findAllByCallIdAndApplicationTypeIsNull(call.getId())).thenReturn(List.of(new ScholarshipCallForm(call, version(FormPurpose.EXAM), null)));
        when(sessions.findAllByCallIdOrderByName(call.getId())).thenReturn(List.of(new ScholarshipTrainingSession(call, "Inducción", BigDecimal.TEN)));
        assertTrue(merit.list(call.getId()).applicants().isEmpty());
        verifyNoInteractions(applications, attempts);
    }

    private ScholarshipCall call() {
        var period = new ScholarshipPeriod("Periodo", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30));
        var category = new ScholarshipCategory("A", "A", BigDecimal.TEN, BigDecimal.TEN);
        return new ScholarshipCall(period, "Convocatoria", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1),
                6, new BigDecimal("10000"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
    }

    private ScholarshipFormVersion version(FormPurpose purpose) {
        var admin = new User("admin@test", "Admin", "Uno", "hash", null, Instant.now());
        var form = new ScholarshipDynamicForm("Formulario", purpose, admin, Instant.now());
        var version = new ScholarshipFormVersion(form, 1, Instant.now());
        version.addField(new ScholarshipFormField(version, "name", "Nombre", null, FormFieldType.SHORT_TEXT,
                true, 0, null, null, null, null, null, List.of(), purpose == FormPurpose.EXAM ? "\"A\"" : null,
                purpose == FormPurpose.EXAM ? BigDecimal.ONE : null, List.of()));
        return version;
    }
}
