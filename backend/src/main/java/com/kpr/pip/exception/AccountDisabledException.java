package com.kpr.pip.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an operation targets a user account that has been deactivated or suspended.
 */
public class AccountDisabledException extends AuthException {

    private static final String DEFAULT_DETAIL = "This user account has been disabled.";

    public AccountDisabledException() {
        this(DEFAULT_DETAIL);
    }

    public AccountDisabledException(String detail) {
        super(
            HttpStatus.FORBIDDEN,
            "ACCOUNT_DISABLED",
            "Account Disabled",
            "account-disabled",
            detail
        );
    }
}
