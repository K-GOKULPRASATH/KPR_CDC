package com.kpr.pip.exception;

import java.util.UUID;
import org.springframework.http.HttpStatus;

/**
 * Thrown when an administrative user governance operation references a non-existent user ID.
 */
public class UserNotFoundException extends AuthException {

    public UserNotFoundException(UUID userId) {
        super(
            HttpStatus.NOT_FOUND,
            "USER_NOT_FOUND",
            "User Not Found",
            "user-not-found",
            "User not found: " + userId
        );
    }
}
