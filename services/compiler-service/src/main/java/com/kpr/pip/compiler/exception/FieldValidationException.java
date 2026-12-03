package com.kpr.pip.compiler.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Exception raised for request-level or business field validation failures (HTTP 400).
 */
public class FieldValidationException extends CompilerException {

    private final Map<String, String> fieldErrors;

    public FieldValidationException(String message, Map<String, String> fieldErrors) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "validation-error", message);
        this.fieldErrors = fieldErrors != null ? Map.copyOf(fieldErrors) : Map.of();
    }

    public FieldValidationException(String field, String reason) {
        this("Validation failed for field '" + field + "'", Map.of(field, reason));
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
