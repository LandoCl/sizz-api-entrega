package com.zigzag.sizz.scholarship.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import com.zigzag.sizz.scholarship.api.DynamicFormRequests;
import com.zigzag.sizz.scholarship.model.FormFieldType;
import com.zigzag.sizz.scholarship.model.ScholarshipFormField;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class FormAnswerValidator {
    private FormAnswerValidator() {}

    static void validate(ScholarshipFormField field, Object value) {
        validate(field.getType(), field.getLabel(), field.isRequired(), field.getMinLength(), field.getMaxLength(),
                field.getMinValue(), field.getMaxValue(), field.getOptions().stream().map(ScholarshipFormField.FieldOption::getValue).toList(), value);
    }

    static void validate(DynamicFormRequests.Field field, Object value) {
        validate(field.type(), field.label(), field.required(), field.minLength(), field.maxLength(), field.minValue(), field.maxValue(),
                field.options() == null ? List.of() : field.options().stream().map(option -> option.value().trim()).toList(), value);
    }

    private static void validate(FormFieldType type, String label, boolean required, Integer minLength, Integer maxLength,
                                 BigDecimal minValue, BigDecimal maxValue, List<String> options, Object value) {
        if (value == null) return;
        var text = value.toString();
        try {
            switch (type) {
                case SHORT_TEXT, PARAGRAPH, PHONE, EMAIL -> {
                    if (!(value instanceof String)) throw new IllegalArgumentException();
                    if (minLength != null && text.length() < minLength) throw new IllegalArgumentException();
                    if (maxLength != null && text.length() > maxLength) throw new IllegalArgumentException();
                    if (type == FormFieldType.PHONE && !text.matches("[+0-9() .-]{7,24}")) throw new IllegalArgumentException();
                    if (type == FormFieldType.EMAIL && !text.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) throw new IllegalArgumentException();
                }
                case NUMBER -> {
                    var number = new BigDecimal(text);
                    if (minValue != null && number.compareTo(minValue) < 0) throw new IllegalArgumentException();
                    if (maxValue != null && number.compareTo(maxValue) > 0) throw new IllegalArgumentException();
                }
                case DATE -> LocalDate.parse(text);
                case TIME -> LocalTime.parse(text);
                case YES_NO -> { if (!(value instanceof Boolean)) throw new IllegalArgumentException(); }
                case SINGLE_SELECT -> { if (!options.contains(value)) throw new IllegalArgumentException(); }
                case MULTI_SELECT -> {
                    if (!(value instanceof List<?> list) || (required && list.isEmpty())
                            || list.stream().distinct().count() != list.size()
                            || list.stream().anyMatch(item -> !options.contains(item))) throw new IllegalArgumentException();
                }
                default -> throw new IllegalArgumentException();
            }
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La respuesta para '" + label + "' no cumple el tipo o los límites permitidos");
        }
    }
}
