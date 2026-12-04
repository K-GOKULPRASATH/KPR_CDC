package com.kpr.pip.analytics.exception;

import org.springframework.http.HttpStatus;

public class ConflictException extends AnalyticsException {

    public ConflictException(String errorCode, String detail) {
        super(HttpStatus.CONFLICT, "conflict", "Resource Conflict", errorCode, detail);
    }
}
