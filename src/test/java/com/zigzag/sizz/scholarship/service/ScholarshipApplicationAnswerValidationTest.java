package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

import java.time.Instant;
import java.util.List;
import java.math.BigDecimal;
import com.zigzag.sizz.common.service.LocalStorageService;
import com.zigzag.sizz.common.service.StorageService;
import com.zigzag.sizz.scholarship.model.FormFieldType;
import com.zigzag.sizz.scholarship.model.ScholarshipDynamicForm;
import com.zigzag.sizz.scholarship.model.ScholarshipFormField;
import com.zigzag.sizz.scholarship.model.ScholarshipFormVersion;
import com.zigzag.sizz.scholarship.repository.*;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

class ScholarshipApplicationAnswerValidationTest {
    private final ScholarshipCallRepository calls = mock(ScholarshipCallRepository.class);
    private final StorageService storage = new LocalStorageService("target/test-uploads");
    private final ScholarshipApplicationService service = new ScholarshipApplicationService(
            calls, mock(ScholarshipCallFormRepository.class),
            mock(ScholarshipPeriodRepository.class), mock(ScholarshipGrantRepository.class),
            mock(ScholarshipApplicationRepository.class), mock(ScholarshipApplicationAnswerRepository.class),
            mock(ScholarshipApplicationFileRepository.class), mock(UserRepository.class), JsonMapper.builder().build(), storage);

    @Test
    void pausedCallsRejectNewApplicationsWithAnExplicitMessage() {
        var call = mock(com.zigzag.sizz.scholarship.model.ScholarshipCall.class);
        var id = java.util.UUID.randomUUID();
        org.mockito.Mockito.when(calls.findById(id)).thenReturn(java.util.Optional.of(call));
        org.mockito.Mockito.when(call.getStatus()).thenReturn(com.zigzag.sizz.scholarship.model.CallStatus.PAUSED);
        var error = assertThrows(ResponseStatusException.class, () -> service.create(
                new com.zigzag.sizz.scholarship.api.ApplicationRequests.Create(id), java.util.UUID.randomUUID()));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertTrue(error.getReason().contains("pausada"));
    }

    @Test
    void validatesEmailAndRejectsMalformedAddress() {
        service.validateAnswer(field(FormFieldType.EMAIL), "student@example.edu");
        assertBadAnswer(field(FormFieldType.EMAIL), "not-an-email");
    }

    @Test
    void enforcesNumberBoundsAndSelectOptions() {
        service.validateAnswer(field(FormFieldType.NUMBER), new BigDecimal("18"));
        assertBadAnswer(field(FormFieldType.NUMBER), new BigDecimal("101"));
        service.validateAnswer(field(FormFieldType.SINGLE_SELECT), "yes");
        assertBadAnswer(field(FormFieldType.SINGLE_SELECT), "other");
    }

    @Test
    void enforcesTypedBooleanAndMultiSelectValues() {
        service.validateAnswer(field(FormFieldType.YES_NO), true);
        assertBadAnswer(field(FormFieldType.YES_NO), "true");
        service.validateAnswer(field(FormFieldType.MULTI_SELECT), List.of("yes", "no"));
        assertBadAnswer(field(FormFieldType.MULTI_SELECT), List.of("unknown"));
        assertBadAnswer(field(FormFieldType.MULTI_SELECT), List.of());
        assertBadAnswer(field(FormFieldType.MULTI_SELECT), List.of("yes", "yes"));
    }

    private void assertBadAnswer(ScholarshipFormField field, Object value) {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.validateAnswer(field, value)).getStatusCode());
    }

    private static ScholarshipFormField field(FormFieldType type) {
        var form = new ScholarshipDynamicForm("test", com.zigzag.sizz.scholarship.model.FormPurpose.APPLICATION,
                mock(com.zigzag.sizz.user.model.User.class), Instant.now());
        var version = new ScholarshipFormVersion(form, 1, Instant.now());
        return new ScholarshipFormField(version, "answer", "Respuesta", null, type, true, 0,
                null, null, type == FormFieldType.NUMBER ? BigDecimal.ZERO : null,
                type == FormFieldType.NUMBER ? new BigDecimal("100") : null,
                null, List.of(), null, null, List.of(
                        new ScholarshipFormField.FieldOption("yes", "Sí"), new ScholarshipFormField.FieldOption("no", "No")));
    }
}
