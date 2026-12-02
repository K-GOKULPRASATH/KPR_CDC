package com.kpr.pip.exception;

import org.springframework.http.HttpStatus;

/**
 * Base domain exception for authentication and authorization workflows mapped to RFC 7807 ProblemDetail.
 */
public abstract class AuthException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;
    private final String title;
    private final String typeSuffix;

    protected AuthException(
        HttpStatus status,
        String errorCode,
        String title,
        String typeSuffix,
        String detail
    ) {
        super(detail);
        this.status = status;
        this.errorCode = errorCode;
        this.title = title;
        this.typeSuffix = typeSuffix;
    }

    protected AuthException(
        HttpStatus status,
        String errorCode,
        String title,
        String typeSuffix,
        String detail,
        Throwable cause
    ) {
        super(detail, cause);
        this.status = status;
        this.errorCode = errorCode;
        this.title = title;
        this.typeSuffix = typeSuffix;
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
}
