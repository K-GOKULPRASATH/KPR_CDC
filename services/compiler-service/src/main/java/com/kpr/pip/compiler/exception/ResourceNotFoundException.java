package com.kpr.pip.compiler.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception raised when a coding problem, test case, or submission does not exist (HTTP 404).
 */
public class ResourceNotFoundException extends CompilerException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "resource-not-found", message);
    }
}
