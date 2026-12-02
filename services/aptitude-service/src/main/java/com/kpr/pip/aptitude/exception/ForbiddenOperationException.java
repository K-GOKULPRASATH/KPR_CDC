package com.kpr.pip.aptitude.exception;

import org.springframework.http.HttpStatus;

public class ForbiddenOperationException extends AptitudeException {

    public ForbiddenOperationException(String errorCode, String detail) {
        super(
            HttpStatus.FORBIDDEN,
            errorCode,
            "Access Denied",
            errorCode.toLowerCase().replace('_', '-'),
            detail
        );
    }
}
