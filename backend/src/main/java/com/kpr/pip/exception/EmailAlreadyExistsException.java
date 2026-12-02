package com.kpr.pip.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when registration attempts to use an email address already associated with an account.
 */
public class EmailAlreadyExistsException extends AuthException {

    private static final String DEFAULT_DETAIL = "An account with this email address already exists.";

    public EmailAlreadyExistsException() {
        this(DEFAULT_DETAIL);
    }

    public EmailAlreadyExistsException(String detail) {
        super(
            HttpStatus.CONFLICT,
            "EMAIL_ALREADY_EXISTS",
            "Email Already Exists",
            "email-already-exists",
            detail
        );
    }
}
