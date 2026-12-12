package com.zigzag.sizz.auth.exception;

import java.util.List;

public record ApiErrorResponse(String code, String message, List<FieldError> details) {
    public record FieldError(String field, String message) {}
}
