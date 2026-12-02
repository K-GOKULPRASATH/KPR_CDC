package com.kpr.pip.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a previously rotated or revoked refresh token is presented again, indicating potential theft.
 */
public class TokenReuseDetectedException extends AuthException {

    private static final String DEFAULT_DETAIL =
        "Refresh token reuse detected. All active sessions in this token family have been revoked.";

    public TokenReuseDetectedException() {
        this(DEFAULT_DETAIL);
    }

    public TokenReuseDetectedException(String detail) {
        super(
            HttpStatus.UNAUTHORIZED,
            "TOKEN_REUSED",
            "Refresh Token Reuse Detected",
            "token-reused",
            detail
        );
    }
}
