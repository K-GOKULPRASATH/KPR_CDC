package com.kpr.pip.aptitude.exception;

import org.springframework.http.HttpStatus;

public class ConflictException extends AptitudeException {

    public ConflictException(String errorCode, String title, String detail) {
        super(
            HttpStatus.CONFLICT,
            errorCode,
            title,
            errorCode.toLowerCase().replace('_', '-'),
            detail
        );
    }
}
