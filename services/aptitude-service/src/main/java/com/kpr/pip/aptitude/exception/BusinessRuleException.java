package com.kpr.pip.aptitude.exception;

import org.springframework.http.HttpStatus;

public class BusinessRuleException extends AptitudeException {

    public BusinessRuleException(String errorCode, String title, String detail) {
        super(
            HttpStatus.UNPROCESSABLE_ENTITY,
            errorCode,
            title,
            errorCode.toLowerCase().replace('_', '-'),
            detail
        );
    }
}
