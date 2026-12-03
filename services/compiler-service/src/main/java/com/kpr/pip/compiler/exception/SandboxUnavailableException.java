package com.kpr.pip.compiler.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception raised when a required compiler toolchain or internal sandbox configuration is unavailable (HTTP 503).
 */
public class SandboxUnavailableException extends CompilerException {

    public SandboxUnavailableException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "SANDBOX_UNAVAILABLE", "sandbox-unavailable", message);
    }

    public SandboxUnavailableException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "SANDBOX_UNAVAILABLE", "sandbox-unavailable", message, cause);
    }
}
