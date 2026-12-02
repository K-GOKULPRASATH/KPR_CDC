package com.kpr.pip.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a refresh or access token is malformed, unknown, or expired.
 */
public class InvalidTokenException extends AuthException {

    public static final String CODE_TOKEN_INVALID = "TOKEN_INVALID";
    public static final String CODE_TOKEN_EXPIRED = "TOKEN_EXPIRED";

    public InvalidTokenException(String errorCode, String detail) {
        super(
            HttpStatus.UNAUTHORIZED,
            resolveErrorCode(errorCode),
            resolveTitle(errorCode),
            resolveTypeSuffix(errorCode),
            detail
        );
    }

    public static InvalidTokenException invalid(String detail) {
        return new InvalidTokenException(CODE_TOKEN_INVALID, detail);
    }

    public static InvalidTokenException expired(String detail) {
        return new InvalidTokenException(CODE_TOKEN_EXPIRED, detail);
    }

    private static String resolveErrorCode(String errorCode) {
        return CODE_TOKEN_EXPIRED.equals(errorCode) ? CODE_TOKEN_EXPIRED : CODE_TOKEN_INVALID;
    }

    private static String resolveTitle(String errorCode) {
        return CODE_TOKEN_EXPIRED.equals(errorCode) ? "Token Expired" : "Invalid Token";
    }

    private static String resolveTypeSuffix(String errorCode) {
        return CODE_TOKEN_EXPIRED.equals(errorCode) ? "token-expired" : "token-invalid";
    }
}
