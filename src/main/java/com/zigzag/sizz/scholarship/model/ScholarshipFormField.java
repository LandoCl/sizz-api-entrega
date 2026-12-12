package com.zigzag.sizz.scholarship.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "scholarship_form_field", uniqueConstraints =
        @UniqueConstraint(name = "scholarship_form_field_key_uk", columnNames = {"version_id", "field_key"}))
public class ScholarshipFormField {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private ScholarshipFormVersion version;

    @Column(name = "field_key", nullable = false, length = 64)
    private String key;

    @Column(nullable = false, length = 160)
    private String label;

    @Column(name = "help_text", length = 500)
    private String helpText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private FormFieldType type;

    @Column(nullable = false)
    private boolean required;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "min_length")
    private Integer minLength;

    @Column(name = "max_length")
    private Integer maxLength;

    @Column(name = "min_value", precision = 16, scale = 4)
    private BigDecimal minValue;

    @Column(name = "max_value", precision = 16, scale = 4)
    private BigDecimal maxValue;

    @Column(name = "max_file_bytes")
    private Long maxFileBytes;

    @ElementCollection
    @CollectionTable(name = "scholarship_form_field_file_type", joinColumns = @JoinColumn(name = "field_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "file_type", nullable = false, length = 12)
    @OrderColumn(name = "sort_order")
    private List<AllowedFileType> allowedFileTypes = new ArrayList<>();

    @Column(name = "correct_answer_json", columnDefinition = "TEXT")
    private String correctAnswerJson;

    @Column(name = "score_weight", precision = 8, scale = 3)
    private BigDecimal scoreWeight;

    @ElementCollection
    @CollectionTable(name = "scholarship_form_field_option", joinColumns = @JoinColumn(name = "field_id"))
    @OrderColumn(name = "sort_order")
    private List<FieldOption> options = new ArrayList<>();

    protected ScholarshipFormField() {}

    public ScholarshipFormField(ScholarshipFormVersion version, String key, String label, String helpText,
                                FormFieldType type, boolean required, int sortOrder, Integer minLength,
                                Integer maxLength, BigDecimal minValue, BigDecimal maxValue,
                                Long maxFileBytes, List<AllowedFileType> allowedFileTypes, String correctAnswerJson,
                                BigDecimal scoreWeight, List<FieldOption> options) {
        this.id = UuidV7.generate();
        this.version = version;
        this.key = key;
        this.label = label.trim();
        this.helpText = helpText;
        this.type = type;
        this.required = required;
        this.sortOrder = sortOrder;
        this.minLength = minLength;
        this.maxLength = maxLength;
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.maxFileBytes = maxFileBytes;
        this.allowedFileTypes = new ArrayList<>(allowedFileTypes);
        this.correctAnswerJson = correctAnswerJson;
        this.scoreWeight = scoreWeight;
        this.options = new ArrayList<>(options);
    }

    public UUID getId() { return id; }
    public ScholarshipFormVersion getVersion() { return version; }
    public String getKey() { return key; }
    public String getLabel() { return label; }
    public String getHelpText() { return helpText; }
    public FormFieldType getType() { return type; }
    public boolean isRequired() { return required; }
    public int getSortOrder() { return sortOrder; }
    public Integer getMinLength() { return minLength; }
    public Integer getMaxLength() { return maxLength; }
    public BigDecimal getMinValue() { return minValue; }
    public BigDecimal getMaxValue() { return maxValue; }
    public Long getMaxFileBytes() { return maxFileBytes; }
    public List<AllowedFileType> getAllowedFileTypes() { return List.copyOf(allowedFileTypes); }
    public String getCorrectAnswerJson() { return correctAnswerJson; }
    public BigDecimal getScoreWeight() { return scoreWeight; }
    public List<FieldOption> getOptions() { return List.copyOf(options); }

    @Embeddable
    public static class FieldOption {
        @Column(name = "option_value", nullable = false, length = 160)
        private String value;
        @Column(name = "option_label", nullable = false, length = 160)
        private String label;

        protected FieldOption() {}
        public FieldOption(String value, String label) { this.value = value; this.label = label; }
        public String getValue() { return value; }
        public String getLabel() { return label; }
    }
}
