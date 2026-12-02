package com.kpr.pip.aptitude.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Base domain exception mapped to RFC 7807 {@code ProblemDetail}.
 */
public abstract class AptitudeException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;
    private final String title;
    private final String typeSuffix;
    private final Map<String, String> fieldErrors;

    protected AptitudeException(
        HttpStatus status,
        String errorCode,
        String title,
        String typeSuffix,
        String detail
    ) {
        this(status, errorCode, title, typeSuffix, detail, null);
    }

    protected AptitudeException(
        HttpStatus status,
        String errorCode,
        String title,
        String typeSuffix,
        String detail,
        Map<String, String> fieldErrors
    ) {
        super(detail);
        this.status = status;
        this.errorCode = errorCode;
        this.title = title;
        this.typeSuffix = typeSuffix;
        this.fieldErrors = fieldErrors != null
            ? Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors))
            : Map.of();
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public String getTitle() {
        return title;
    }

    public String getTypeSuffix() {
        return typeSuffix;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
