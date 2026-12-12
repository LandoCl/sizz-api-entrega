package com.zigzag.sizz.scholarship.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ApplicationType;
import com.zigzag.sizz.scholarship.model.ScholarshipApplication;
import com.zigzag.sizz.scholarship.model.ScholarshipApplicationFile;

public final class ApplicationResponses {
    private ApplicationResponses() {}
    public record PublicCall(UUID id, String name, UUID periodId, String periodName, LocalDate opensOn, LocalDate closesOn,
                             int durationMonths, Set<ApplicationType> applicationTypes) {}
    public record OpenCall(UUID id, String name, UUID periodId, String periodName, LocalDate opensOn, LocalDate closesOn,
                           int durationMonths, ApplicationType applicationType, Set<ApplicationType> applicationTypes, DynamicFormResponses.Version form) {}
    public record File(UUID id, String fieldKey, String originalName, String mediaType, long sizeBytes, String status,
                       String reviewComment, Instant uploadedAt, String downloadUrl) {
        public static File from(ScholarshipApplicationFile file) {
            return new File(file.getId(), file.getFieldKey(), file.getOriginalName(), file.getMediaType(), file.getSizeBytes(),
                    file.getStatus().name(), file.getReviewComment(), file.getUploadedAt(),
                    "/api/scholarships/applications/" + file.getApplication().getId() + "/files/" + file.getId());
        }
    }
    public record Application(UUID id, UUID callId, UUID periodId, String periodName, ApplicationType applicationType,
                              String status, Instant createdAt, Instant submittedAt, DynamicFormResponses.Version form,
                              Map<String, Object> answers, List<File> files) {
        public static Application from(ScholarshipApplication application, Map<String, Object> answers,
                                        List<ScholarshipApplicationFile> files) {
            return new Application(application.getId(), application.getCall().getId(), application.getPeriod().getId(),
                    application.getPeriod().getName(), application.getApplicationType(), application.getStatus().name(),
                    application.getCreatedAt(), application.getSubmittedAt(), DynamicFormResponses.Version.from(application.getFormVersion()),
                    answers, files.stream().map(File::from).toList());
        }
    }
    public record AdminApplication(Application application, UUID studentId, String email, String firstName, String lastName) {}
}
