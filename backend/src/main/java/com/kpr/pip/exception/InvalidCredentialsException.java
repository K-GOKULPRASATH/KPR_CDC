package com.kpr.pip.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when login credentials are invalid or an authenticated principal cannot be resolved.
 */
public class InvalidCredentialsException extends AuthException {

    private static final String DEFAULT_DETAIL = "Invalid email or password.";

    public InvalidCredentialsException() {
        this(DEFAULT_DETAIL);
    }

    public InvalidCredentialsException(String detail) {
        super(
            HttpStatus.UNAUTHORIZED,
            "INVALID_CREDENTIALS",
            "Invalid Credentials",
            "invalid-credentials",
            detail
        );
    }
}
