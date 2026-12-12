package com.zigzag.sizz.scholarship.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ApplicationType;
import com.zigzag.sizz.scholarship.model.FormFieldType;
import com.zigzag.sizz.scholarship.model.AllowedFileType;
import com.zigzag.sizz.scholarship.model.FormPurpose;
import com.zigzag.sizz.scholarship.model.ScholarshipCallForm;
import com.zigzag.sizz.scholarship.model.ScholarshipDynamicForm;
import com.zigzag.sizz.scholarship.model.ScholarshipFormField;
import com.zigzag.sizz.scholarship.model.ScholarshipFormVersion;
import tools.jackson.databind.json.JsonMapper;

public final class DynamicFormResponses {
    private DynamicFormResponses() {}
    private static final tools.jackson.databind.ObjectMapper JSON = JsonMapper.builder().build();

    public record Form(UUID id, String name, FormPurpose purpose, boolean active, List<Version> versions) {
        public static Form from(ScholarshipDynamicForm form) {
            return new Form(form.getId(), form.getName(), form.getPurpose(), form.isActive(),
                    form.getVersions().stream().map(Version::fromForAdmin).toList());
        }
    }

    public record Version(UUID id, int version, Instant createdAt, List<Field> fields) {
        public static Version from(ScholarshipFormVersion version) {
            return from(version, false);
        }
        public static Version fromForAdmin(ScholarshipFormVersion version) {
            return from(version, true);
        }
        private static Version from(ScholarshipFormVersion version, boolean showAnswers) {
            return new Version(version.getId(), version.getVersionNumber(), version.getCreatedAt(),
                    version.getFields().stream().sorted(java.util.Comparator.comparingInt(ScholarshipFormField::getSortOrder))
                            .map(field -> Field.from(field, showAnswers)).toList());
        }
    }

    public record Field(UUID id, String key, String label, String helpText, FormFieldType type, boolean required,
                        int sortOrder, Integer minLength, Integer maxLength, BigDecimal minValue, BigDecimal maxValue,
                        Long maxFileBytes, List<AllowedFileType> allowedFileTypes, Object correctAnswer,
                        BigDecimal scoreWeight, List<Option> options) {
        private static Field from(ScholarshipFormField field, boolean showAnswer) {
            return new Field(field.getId(), field.getKey(), field.getLabel(), field.getHelpText(), field.getType(),
                    field.isRequired(), field.getSortOrder(), field.getMinLength(), field.getMaxLength(),
                    field.getMinValue(), field.getMaxValue(), field.getMaxFileBytes(), field.getAllowedFileTypes(),
                    showAnswer ? decode(field.getCorrectAnswerJson()) : null, field.getScoreWeight(),
                    field.getOptions().stream().map(option -> new Option(option.getValue(), option.getLabel())).toList());
        }
        private static Object decode(String value) {
            if (value == null) return null;
            try { return JSON.readValue(value, Object.class); }
            catch (Exception exception) { throw new IllegalStateException("Stored exam key is not valid JSON", exception); }
        }
    }

    public record Option(String value, String label) {}

    public record CallForm(UUID id, UUID formId, String formName, FormPurpose purpose, UUID formVersionId,
                           int version, ApplicationType applicationType) {
        public static CallForm from(ScholarshipCallForm assignment) {
            var version = assignment.getFormVersion();
            return new CallForm(assignment.getId(), version.getForm().getId(), version.getForm().getName(),
                    version.getForm().getPurpose(), version.getId(), version.getVersionNumber(), assignment.getApplicationType());
        }
    }
}
