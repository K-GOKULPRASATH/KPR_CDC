package com.kpr.pip.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

/**
 * Factory for building uniform RFC 7807 {@link ProblemDetail} payloads across REST exception handlers
 * and Spring Security authentication/access-denied handlers.
 */
@Component
public class ProblemDetailFactory {

    private static final String PROBLEM_TYPE_BASE = "https://kpr-pip.local/problems/";

    public ProblemDetail build(
        HttpStatus status,
        String typeSuffix,
        String title,
        String detail,
        String errorCode,
        HttpServletRequest request
    ) {
        return build(status, typeSuffix, title, detail, errorCode, request, null);
    }

    public ProblemDetail build(
        HttpStatus status,
        String typeSuffix,
        String title,
        String detail,
        String errorCode,
        HttpServletRequest request,
        Map<String, String> fieldErrors
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(PROBLEM_TYPE_BASE + typeSuffix));
        problem.setTitle(title);

        if (request != null) {
            String requestUri = request.getRequestURI();
            if (requestUri != null && !requestUri.isBlank()) {
                problem.setInstance(URI.create(requestUri));
            }
        }

        problem.setProperty("timestamp", Instant.now());
        problem.setProperty("errorCode", errorCode);

        if (fieldErrors != null && !fieldErrors.isEmpty()) {
            problem.setProperty("fieldErrors", fieldErrors);
        }

        return problem;
    }

    public ProblemDetail fromAuthException(AuthException ex, HttpServletRequest request) {
        return build(
            ex.getStatus(),
            ex.getTypeSuffix(),
            ex.getTitle(),
            ex.getMessage(),
            ex.getErrorCode(),
            request
        );
    }
}
