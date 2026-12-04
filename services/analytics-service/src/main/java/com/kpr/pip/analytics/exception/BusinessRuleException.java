package com.kpr.pip.analytics.exception;

import org.springframework.http.HttpStatus;

public class BusinessRuleException extends AnalyticsException {

    public BusinessRuleException(String errorCode, String detail) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "business-rule-violation", "Unprocessable Request", errorCode, detail);
    }
}
