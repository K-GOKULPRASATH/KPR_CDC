package com.kpr.pip.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Domain validation exception carrying structured {@code fieldErrors} mapped to RFC 7807
 * {@code 400 VALIDATION_FAILED} ProblemDetail responses.
 */
public class FieldValidationException extends AuthException {

    private final Map<String, String> fieldErrors;

    public FieldValidationException(String field, String fieldMessage) {
        this("One or more request fields failed validation.", Map.of(field, fieldMessage));
    }

    public FieldValidationException(String detail, Map<String, String> fieldErrors) {
        super(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_FAILED",
            "Validation Failed",
            "validation-failed",
            detail
        );
        this.fieldErrors = fieldErrors != null
            ? Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors))
            : Map.of();
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
