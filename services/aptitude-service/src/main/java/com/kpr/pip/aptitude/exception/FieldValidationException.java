package com.kpr.pip.aptitude.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

public class FieldValidationException extends AptitudeException {

    public FieldValidationException(String field, String fieldMessage) {
        super(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_FAILED",
            "Validation Failed",
            "validation-failed",
            "One or more request fields failed validation.",
            Map.of(field, fieldMessage)
        );
    }

    public FieldValidationException(String detail, Map<String, String> fieldErrors) {
        super(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_FAILED",
            "Validation Failed",
            "validation-failed",
            detail,
            fieldErrors
        );
    }
}
