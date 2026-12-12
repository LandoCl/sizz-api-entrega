package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.util.List;
import java.time.Instant;
import java.util.UUID;
import com.zigzag.sizz.scholarship.api.DynamicFormRequests;
import com.zigzag.sizz.scholarship.api.DynamicFormResponses;
import com.zigzag.sizz.scholarship.model.AllowedFileType;
import com.zigzag.sizz.scholarship.model.FormFieldType;
import com.zigzag.sizz.scholarship.model.FormPurpose;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.scholarship.repository.*;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

class DynamicFormServiceTest {
    private final ScholarshipDynamicFormRepository forms = mock(ScholarshipDynamicFormRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final DynamicFormService service = new DynamicFormService(forms, mock(ScholarshipFormVersionRepository.class),
            mock(ScholarshipCallFormRepository.class), mock(ScholarshipCallRepository.class), users,
            JsonMapper.builder().build(), mock(ScholarshipGrantRepository.class));

    @Test
    void rejectsExamQuestionWithoutAnswerKeyBeforeDatabaseAccess() {
        var request = new DynamicFormRequests.Create("Examen", FormPurpose.EXAM,
                List.of(field("q1", FormFieldType.SHORT_TEXT, null, null, null)));

        var error = assertThrows(ResponseStatusException.class, () -> service.create(request, UUID.randomUUID()));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(forms);
    }

    @Test
    void rejectsApplicationFormWithExamScoringMetadata() {
        var request = new DynamicFormRequests.Create("Solicitud", FormPurpose.APPLICATION,
                List.of(field("q1", FormFieldType.SHORT_TEXT, "correct", new java.math.BigDecimal("1"), null)));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.create(request, UUID.randomUUID())).getStatusCode());
        verifyNoInteractions(forms);
    }

    @Test
    void requiresExplicitFileTypeOnFileFields() {
        var request = new DynamicFormRequests.Create("Solicitud", FormPurpose.APPLICATION,
                List.of(field("proof", FormFieldType.FILE, null, null, List.of())));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.create(request, UUID.randomUUID())).getStatusCode());
        verifyNoInteractions(forms);
    }

    @Test
    void rejectsExamAnswerOutsideChoiceOptions() {
        var question = new DynamicFormRequests.Field("choice", "Opción", null, FormFieldType.SINGLE_SELECT,
                true, 0, null, null, null, null, null, null, "missing", java.math.BigDecimal.ONE,
                List.of(new DynamicFormRequests.Option("valid", "Válido")));
        var request = new DynamicFormRequests.Create("Examen", FormPurpose.EXAM, List.of(question));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.create(request, UUID.randomUUID())).getStatusCode());
        verifyNoInteractions(forms);
    }

    @Test
    void createsVersionedFormWithFileDefaultsAndSortedFields() {
        UUID adminId = UUID.randomUUID();
        var admin = new User("admin@test", "Admin", "One", "hash", null, Instant.now());
        when(users.findById(adminId)).thenReturn(java.util.Optional.of(admin));
        when(forms.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var text = new DynamicFormRequests.Field("name", "Nombre", null, FormFieldType.SHORT_TEXT,
                true, 2, null, 120, null, null, null, null, null, null, null);
        var file = new DynamicFormRequests.Field("proof", "Comprobante", null, FormFieldType.FILE,
                true, 1, null, null, null, null, null, List.of(AllowedFileType.PDF), null, null, null);

        var result = service.create(new DynamicFormRequests.Create("Solicitud", FormPurpose.APPLICATION,
                List.of(text, file)), adminId);

        assertEquals(1, result.versions().getFirst().version());
        assertEquals(List.of("proof", "name"), result.versions().getFirst().fields().stream()
                .map(DynamicFormResponses.Field::key).toList());
        assertEquals(10L * 1024 * 1024, result.versions().getFirst().fields().getFirst().maxFileBytes());
        assertEquals(List.of(AllowedFileType.PDF), result.versions().getFirst().fields().getFirst().allowedFileTypes());
    }

    @Test
    void examAnswerKeysUseTheSameTextValidationAsStudentAnswers() {
        UUID adminId = UUID.randomUUID();
        when(users.findById(adminId)).thenReturn(java.util.Optional.of(new User("admin@test", "A", "B", "hash", null, Instant.now())));
        when(forms.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        for (var type : List.of(FormFieldType.EMAIL, FormFieldType.PHONE, FormFieldType.SHORT_TEXT)) {
            String valid = type == FormFieldType.EMAIL ? "student@example.edu" : type == FormFieldType.PHONE ? "+52 492 1234567" : "respuesta";
            var invalid = new DynamicFormRequests.Field("q", "Pregunta", null, type, true, 0, 5, 60,
                    null, null, null, null, "bad", java.math.BigDecimal.ONE, null);
            assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> service.create(
                    new DynamicFormRequests.Create("Exam", FormPurpose.EXAM, List.of(invalid)), adminId)).getStatusCode());
            var result = service.create(new DynamicFormRequests.Create("Exam", FormPurpose.EXAM,
                    List.of(field("q", type, valid, java.math.BigDecimal.ONE, null))), adminId);
            assertEquals(valid, result.versions().getFirst().fields().getFirst().correctAnswer());
            assertTrue(ExamScoring.matches(type, valid, valid));
        }
        for (var type : List.of(FormFieldType.EMAIL, FormFieldType.PHONE)) {
            assertThrows(ResponseStatusException.class, () -> service.create(new DynamicFormRequests.Create("Exam", FormPurpose.EXAM,
                    List.of(field("q", type, "not-valid", java.math.BigDecimal.ONE, null))), adminId));
        }
    }

    private static DynamicFormRequests.Field field(String key, FormFieldType type, Object answer,
            java.math.BigDecimal weight, List<AllowedFileType> fileTypes) {
        return new DynamicFormRequests.Field(key, key, null, type, true, 0, null, null, null, null,
                null, fileTypes, answer, weight, null);
    }
}
