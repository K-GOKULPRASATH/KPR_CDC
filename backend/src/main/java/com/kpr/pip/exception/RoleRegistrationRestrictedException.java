package com.kpr.pip.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when public registration requests a privileged role that is restricted by server policy.
 */
public class RoleRegistrationRestrictedException extends AuthException {

    private static final String DEFAULT_DETAIL = "Self-registration for the requested role is not permitted.";

    public RoleRegistrationRestrictedException() {
        this(DEFAULT_DETAIL);
    }

    public RoleRegistrationRestrictedException(String detail) {
        super(
            HttpStatus.FORBIDDEN,
            "ROLE_REGISTRATION_RESTRICTED",
            "Role Registration Restricted",
            "role-registration-restricted",
            detail
        );
    }
}
