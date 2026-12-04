package com.kpr.pip.analytics.exception;

import org.springframework.http.HttpStatus;

public class ForbiddenOperationException extends AnalyticsException {

    public ForbiddenOperationException(String errorCode, String detail) {
        super(HttpStatus.FORBIDDEN, "access-denied", "Access Denied", errorCode, detail);
    }
}
