package com.kpr.pip.compiler.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception raised on slug collisions or invalid state conflicts (HTTP 409).
 */
public class ConflictException extends CompilerException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "RESOURCE_CONFLICT", "resource-conflict", message);
    }
}
