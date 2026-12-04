package com.kpr.pip.analytics.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends AnalyticsException {

    public ResourceNotFoundException(String errorCode, String detail) {
        super(HttpStatus.NOT_FOUND, "not-found", "Resource Not Found", errorCode, detail);
    }
}
