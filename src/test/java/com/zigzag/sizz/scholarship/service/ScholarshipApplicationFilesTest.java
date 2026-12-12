package com.zigzag.sizz.scholarship.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import com.zigzag.sizz.common.service.LocalStorageService;
import com.zigzag.sizz.common.service.StorageService;
import com.zigzag.sizz.scholarship.api.ApplicationReviewRequest;
import com.zigzag.sizz.scholarship.api.ApplicationRequests;
import com.zigzag.sizz.scholarship.model.*;
import com.zigzag.sizz.scholarship.repository.*;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

class ScholarshipApplicationFilesTest {
    @TempDir Path storage;

    @Test
    void rejectsFileWithPdfNameButNonPdfContent() {
        var f = fixture(storage, 1);
        when(f.applications.findByIdAndStudentId(f.application.getId(), f.student.getId())).thenReturn(Optional.of(f.application));
        var fakePdf = new MockMultipartFile("file", "proof.pdf", "application/pdf", "not a pdf".getBytes());

        var error = assertThrows(ResponseStatusException.class,
                () -> f.service.upload(f.application.getId(), "proof", fakePdf, f.student.getId()));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(f.files, never()).save(any());
    }

    @Test
    void acceptsPdfByContentAndStripsSubmittedPathFromName() throws Exception {
        var f = fixture(storage, 1);
        when(f.applications.findByIdAndStudentId(f.application.getId(), f.student.getId())).thenReturn(Optional.of(f.application));
        when(f.files.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var pdf = new MockMultipartFile("file", "../../proof.pdf", "application/pdf", "%PDF-1.7\nbody".getBytes());

        var result = f.service.upload(f.application.getId(), "proof", pdf, f.student.getId());

        assertEquals("proof.pdf", result.originalName());
        assertEquals("application/pdf", result.mediaType());
        var saved = org.mockito.ArgumentCaptor.forClass(ScholarshipApplicationFile.class);
        verify(f.files).save(saved.capture());
        assertTrue(Files.isRegularFile(storage.resolve(saved.getValue().getStorageKey())));
    }

    @Test
    void legacySingleFileUploadReplacesExistingFilesForTheField() {
        var f = fixture(storage, 1);
        when(f.applications.findByIdAndStudentId(f.application.getId(), f.student.getId())).thenReturn(Optional.of(f.application));
        when(f.files.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var rejected = new ScholarshipApplicationFile(f.application, "proof", "old.pdf", "old.pdf", "application/pdf", 10);
        rejected.review(ApplicationFileStatus.REJECTED, "Ilegible");
        var pdf = new MockMultipartFile("file", "corrected.pdf", "application/pdf", "%PDF-1.7\ncorrected".getBytes());

        f.service.upload(f.application.getId(), "proof", pdf, f.student.getId());

        verify(f.files).deleteByApplicationIdAndFieldKey(f.application.getId(), "proof");
    }

    @Test
    void explicitNonReplacingSingleUploadKeepsExistingFiles() {
        var f = fixture(storage, 1);
        when(f.applications.findByIdAndStudentId(f.application.getId(), f.student.getId())).thenReturn(Optional.of(f.application));
        when(f.files.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var pdf = new MockMultipartFile("file", "additional.pdf", "application/pdf", "%PDF-1.7\nadditional".getBytes());

        f.service.upload(f.application.getId(), "proof", pdf, f.student.getId(), false);

        verify(f.files, never()).deleteByApplicationIdAndFieldKey(any(), anyString());
    }

    @Test
    void multipleFileUploadAddsEveryFileWithoutReplacingEarlierOnes() {
        var f = fixture(storage, 0);
        addFileField(f, "optional", false);
        when(f.applications.findByIdAndStudentId(f.application.getId(), f.student.getId())).thenReturn(Optional.of(f.application));
        when(f.files.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var first = new MockMultipartFile("files", "one.pdf", "application/pdf", "%PDF-1.7\none".getBytes());
        var second = new MockMultipartFile("files", "two.pdf", "application/pdf", "%PDF-1.7\ntwo".getBytes());

        var saved = f.service.uploadMultiple(f.application.getId(), "optional", List.of(first, second), f.student.getId());

        assertEquals(2, saved.size());
        verify(f.files, times(2)).save(any());
        verify(f.files, never()).deleteByApplicationIdAndFieldKey(any(), anyString());
    }

    @Test
    void deletingOptionalFileDoesNotSubmitAnUnsubmittedDraft() {
        var f = fixture(storage, 0);
        addFileField(f, "optional", false);
        var file = new ScholarshipApplicationFile(f.application, "optional", "optional.pdf", "optional.pdf", "application/pdf", 10);
        when(f.files.findByIdAndApplicationId(file.getId(), f.application.getId())).thenReturn(Optional.of(file));

        f.service.deleteFile(f.application.getId(), file.getId(), f.student.getId());

        assertEquals(ApplicationStatus.DRAFT, f.application.getStatus());
        assertNull(f.application.getSubmittedAt());
    }

    @Test
    void deletingRequiredFileFromSubmittedApplicationReturnsItToDraft() {
        var f = fixture(storage, 1);
        f.application.submit();
        var file = new ScholarshipApplicationFile(f.application, "proof", "proof.pdf", "proof.pdf", "application/pdf", 10);
        when(f.files.findByIdAndApplicationId(file.getId(), f.application.getId())).thenReturn(Optional.of(file));
        when(f.files.existsByApplicationIdAndFieldKey(f.application.getId(), "proof")).thenReturn(false);

        f.service.deleteFile(f.application.getId(), file.getId(), f.student.getId());

        assertEquals(ApplicationStatus.DRAFT, f.application.getStatus());
        assertNotNull(f.application.getSubmittedAt());
    }

    @Test
    void deletingRejectedFileRecalculatesStatusFromRemainingDocuments() {
        var f = fixture(storage, 1);
        addFileField(f, "optional", false);
        f.application.submit();
        f.application.updateReviewStatus(ApplicationStatus.DOCUMENTS_INCOMPLETE);
        var rejected = new ScholarshipApplicationFile(f.application, "optional", "rejected.pdf", "rejected.pdf", "application/pdf", 10);
        rejected.review(ApplicationFileStatus.REJECTED, "Ilegible");
        var approved = new ScholarshipApplicationFile(f.application, "proof", "approved.pdf", "approved.pdf", "application/pdf", 10);
        approved.review(ApplicationFileStatus.APPROVED, null);
        when(f.files.findByIdAndApplicationId(rejected.getId(), f.application.getId())).thenReturn(Optional.of(rejected));
        when(f.files.findAllByApplicationId(f.application.getId())).thenReturn(List.of(approved));

        f.service.deleteFile(f.application.getId(), rejected.getId(), f.student.getId());

        assertEquals(ApplicationStatus.VALIDATED, f.application.getStatus());
    }

    @Test
    void onlyValidatesApplicationAfterEveryRequiredDocumentIsApproved() {
        var f = fixture(storage, 2);
        f.application.submit();
        var first = new ScholarshipApplicationFile(f.application, "proof1", "one.pdf", "one.pdf", "application/pdf", 10);
        var second = new ScholarshipApplicationFile(f.application, "proof2", "two.pdf", "two.pdf", "application/pdf", 10);
        var documents = List.of(first, second);
        when(f.applications.findById(f.application.getId())).thenReturn(Optional.of(f.application));
        when(f.files.findByIdAndApplicationId(first.getId(), f.application.getId())).thenReturn(Optional.of(first));
        when(f.files.findByIdAndApplicationId(second.getId(), f.application.getId())).thenReturn(Optional.of(second));
        when(f.files.findAllByApplicationId(f.application.getId())).thenReturn(documents);

        f.service.reviewFile(f.application.getId(), first.getId(), new ApplicationReviewRequest(ApplicationFileStatus.APPROVED, null));
        assertEquals(ApplicationStatus.SUBMITTED, f.application.getStatus());
        f.service.reviewFile(f.application.getId(), second.getId(), new ApplicationReviewRequest(ApplicationFileStatus.APPROVED, null));
        assertEquals(ApplicationStatus.VALIDATED, f.application.getStatus());
    }

    private static Fixture fixture(Path storage, int fileCount) {
        var calls = mock(ScholarshipCallRepository.class);
        var callForms = mock(ScholarshipCallFormRepository.class);
        var periods = mock(ScholarshipPeriodRepository.class);
        var grants = mock(ScholarshipGrantRepository.class);
        var applications = mock(ScholarshipApplicationRepository.class);
        var answers = mock(ScholarshipApplicationAnswerRepository.class);
        var files = mock(ScholarshipApplicationFileRepository.class);
        var users = mock(UserRepository.class);
        StorageService storageService = new LocalStorageService(storage.toString());
        var service = new ScholarshipApplicationService(calls, callForms, periods, grants, applications, answers,
                files, users, JsonMapper.builder().build(), storageService);
        var student = new User("student@test", "A", "B", "hash", null, Instant.now());
        var period = new ScholarshipPeriod("P", LocalDate.now().minusDays(2), LocalDate.now().plusDays(100));
        var category = new ScholarshipCategory("A", "A", BigDecimal.ONE, BigDecimal.ONE);
        var call = new ScholarshipCall(period, "Call", LocalDate.now().minusDays(1), LocalDate.now().plusDays(1),
                1, new BigDecimal("1000"), Set.of(ApplicationType.NEW_ENTRY), Set.of(category));
        call.changeStatus(CallStatus.OPEN);
        var form = new ScholarshipDynamicForm("Solicitud", FormPurpose.APPLICATION, student, Instant.now());
        var version = new ScholarshipFormVersion(form, 1, Instant.now());
        for (int i = 1; i <= fileCount; i++) version.addField(new ScholarshipFormField(version,
                fileCount == 1 ? "proof" : "proof" + i, "Documento " + i, null, FormFieldType.FILE,
                true, i, null, null, null, null, 1024L, List.of(AllowedFileType.PDF), null, null, List.of()));
        form.addVersion(version);
        var application = new ScholarshipApplication(student, call, ApplicationType.NEW_ENTRY, version);
        when(applications.findByIdForUpdate(application.getId())).thenReturn(Optional.of(application));
        when(files.existsByApplicationIdAndFieldKey(eq(application.getId()), anyString())).thenReturn(true);
        return new Fixture(service, applications, files, student, application, answers);
    }

    private record Fixture(ScholarshipApplicationService service, ScholarshipApplicationRepository applications,
                          ScholarshipApplicationFileRepository files, User student, ScholarshipApplication application,
                          ScholarshipApplicationAnswerRepository answers) {}

    @Test
    void cannotReviewAnUnsubmittedDraft() {
        var f = fixture(storage, 1);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> f.service.reviewFile(
                f.application.getId(), UUID.randomUUID(), new ApplicationReviewRequest(ApplicationFileStatus.APPROVED, null))).getStatusCode());
        assertEquals(ApplicationStatus.DRAFT, f.application.getStatus());
    }

    @Test
    void documentApprovalCannotValidateAnApplicationMissingRequiredAnswers() {
        var f = fixture(storage, 1);
        addRequiredField(f, FormFieldType.SHORT_TEXT);
        f.application.submit();
        var file = new ScholarshipApplicationFile(f.application, "proof", "proof.pdf", "proof.pdf", "application/pdf", 10);
        when(f.files.findByIdAndApplicationId(file.getId(), f.application.getId())).thenReturn(Optional.of(file));
        when(f.files.findAllByApplicationId(f.application.getId())).thenReturn(List.of(file));
        f.service.reviewFile(f.application.getId(), file.getId(), new ApplicationReviewRequest(ApplicationFileStatus.APPROVED, null));
        assertEquals(ApplicationStatus.DRAFT, f.application.getStatus());
    }

    @Test
    void removingRequiredAnswerReturnsApplicationToDraft() {
        var f = fixture(storage, 0);
        addRequiredField(f, FormFieldType.SHORT_TEXT);
        f.application.submit();
        f.application.updateReviewStatus(ApplicationStatus.VALIDATED);
        f.service.saveAnswers(f.application.getId(), new ApplicationRequests.Answers(java.util.Map.of()), f.student.getId());
        assertEquals(ApplicationStatus.DRAFT, f.application.getStatus());
    }

    @Test
    void rejectedOptionalDocumentRemainsIncompleteAfterResubmission() {
        var f = fixture(storage, 0);
        var file = new ScholarshipApplicationFile(f.application, "optional", "proof.pdf", "proof.pdf", "application/pdf", 10);
        file.review(ApplicationFileStatus.REJECTED, "Ilegible");
        when(f.files.findAllByApplicationId(f.application.getId())).thenReturn(List.of(file));
        f.service.submit(f.application.getId(), f.student.getId());
        assertEquals(ApplicationStatus.DOCUMENTS_INCOMPLETE, f.application.getStatus());
    }

    @Test
    void emptyStoredRequiredMultiSelectCannotBeSubmitted() {
        var f = fixture(storage, 0);
        addRequiredField(f, FormFieldType.MULTI_SELECT);
        when(f.answers.findAllByApplicationId(f.application.getId())).thenReturn(List.of(
                new ScholarshipApplicationAnswer(f.application, "required", "[]")));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> f.service.submit(f.application.getId(), f.student.getId())).getStatusCode());
        assertEquals(ApplicationStatus.DRAFT, f.application.getStatus());
    }

    private static void addRequiredField(Fixture f, FormFieldType type) {
        var version = f.application.getFormVersion();
        version.addField(new ScholarshipFormField(version, "required", "Obligatorio", null, type, true, 5,
                null, null, null, null, null, List.of(), null, null,
                type == FormFieldType.MULTI_SELECT ? List.of(new ScholarshipFormField.FieldOption("yes", "Sí")) : List.of()));
    }

    private static void addFileField(Fixture f, String key, boolean required) {
        var version = f.application.getFormVersion();
        version.addField(new ScholarshipFormField(version, key, "Documento opcional", null, FormFieldType.FILE,
                required, 5, null, null, null, null, 1024L, List.of(AllowedFileType.PDF), null, null, List.of()));
    }
}
