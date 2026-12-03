package com.kpr.pip.compiler.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception raised when a semantic business rule is violated (HTTP 422 Unprocessable Content).
 */
public class BusinessRuleException extends CompilerException {

    public BusinessRuleException(String errorCode, String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, errorCode, toSlug(errorCode), message);
    }

    private static String toSlug(String errorCode) {
        return errorCode == null ? "business-rule-violation" : errorCode.toLowerCase().replace('_', '-');
    }
}
