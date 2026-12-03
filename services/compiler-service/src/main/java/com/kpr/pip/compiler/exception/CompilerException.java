package com.kpr.pip.compiler.exception;

import java.net.URI;
import org.springframework.http.HttpStatus;

/**
 * Base domain exception mapped directly to RFC 7807 Problem Details.
 */
public abstract class CompilerException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;
    private final URI type;

    protected CompilerException(HttpStatus status, String errorCode, String typeSlug, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.type = URI.create("https://kpr-pip.edu.in/errors/" + typeSlug);
    }

    protected CompilerException(
        HttpStatus status,
        String errorCode,
        String typeSlug,
        String message,
        Throwable cause
    ) {
        super(message, cause);
        this.status = status;
        this.errorCode = errorCode;
        this.type = URI.create("https://kpr-pip.edu.in/errors/" + typeSlug);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public URI getType() {
        return type;
    }
}
