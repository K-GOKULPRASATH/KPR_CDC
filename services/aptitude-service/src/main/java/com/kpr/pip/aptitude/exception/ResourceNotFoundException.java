package com.kpr.pip.aptitude.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends AptitudeException {

    public ResourceNotFoundException(String errorCode, String title, String detail) {
        super(
            HttpStatus.NOT_FOUND,
            errorCode,
            title,
            errorCode.toLowerCase().replace('_', '-'),
            detail
        );
    }
}
