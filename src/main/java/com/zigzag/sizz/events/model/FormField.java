package com.zigzag.sizz.events.model;

import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Una pregunta del formulario de inscripción de un evento
@Entity
@Table(name = "form_field")
public class FormField {

    @Id
    private UUID id;

    @Column(name = "form_id", nullable = false)
    private UUID formId;

    @Column(name = "field_order", nullable = false)
    private int fieldOrder;

    @Column(nullable = false, length = 300)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(name = "field_type", nullable = false, length = 30)
    private EventFormFieldType type;

    @Column(nullable = false)
    private boolean required;

    @Column(name = "help_text", length = 500)
    private String helpText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "options", columnDefinition = "jsonb")
    private String optionsJson;

    @Column(name = "max_length")
    private Integer maxLength;

    @Column(nullable = false)
    private boolean active;

    protected FormField() {
    }

    public FormField(UUID formId, int fieldOrder, String label, EventFormFieldType type, boolean required,
            String helpText, String optionsJson, Integer maxLength) {
        this.id = UuidV7.generate();
        this.formId = formId;
        this.active = true;
        update(fieldOrder, label, type, required, helpText, optionsJson, maxLength);
    }

    public void update(int fieldOrder, String label, EventFormFieldType type, boolean required,
            String helpText, String optionsJson, Integer maxLength) {
        this.fieldOrder = fieldOrder;
        this.label = label;
        this.type = type;
        this.required = required;
        this.helpText = helpText;
        this.optionsJson = optionsJson;
        this.maxLength = maxLength;
    }

    public void deactivate() {
        this.active = false;
    }

    public UUID getId() { return id; }

    public UUID getFormId() { return formId; }

    public int getFieldOrder() { return fieldOrder; }

    public String getLabel() { return label; }

    public EventFormFieldType getType() { return type; }

    public boolean isRequired() { return required; }

    public String getHelpText() { return helpText; }

    public String getOptionsJson() { return optionsJson; }

    public Integer getMaxLength() { return maxLength; }

    public boolean isActive() { return active; }
}
