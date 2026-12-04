package com.kpr.pip.analytics.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

public class AnalyticsException extends RuntimeException {

    private final HttpStatus status;
    private final String typeSuffix;
    private final String title;
    private final String errorCode;
    private final Map<String, String> fieldErrors;

    public AnalyticsException(
        HttpStatus status,
        String typeSuffix,
        String title,
        String errorCode,
        String detail
    ) {
        this(status, typeSuffix, title, errorCode, detail, null);
    }

    public AnalyticsException(
        HttpStatus status,
        String typeSuffix,
        String title,
        String errorCode,
        String detail,
        Map<String, String> fieldErrors
    ) {
        super(detail);
        this.status = status;
        this.typeSuffix = typeSuffix;
        this.title = title;
        this.errorCode = errorCode;
        this.fieldErrors = fieldErrors;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getTypeSuffix() {
        return typeSuffix;
    }

    public String getTitle() {
        return title;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
