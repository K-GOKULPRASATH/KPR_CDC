package com.kpr.pip.compiler.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception raised when a caller lacks department, cohort, or ownership authorization (HTTP 403).
 */
public class ForbiddenOperationException extends CompilerException {

    public ForbiddenOperationException(String message) {
        super(HttpStatus.FORBIDDEN, "FORBIDDEN_OPERATION", "forbidden", message);
    }

    public ForbiddenOperationException(String errorCode, String message) {
        super(HttpStatus.FORBIDDEN, errorCode, "forbidden", message);
    }
}
