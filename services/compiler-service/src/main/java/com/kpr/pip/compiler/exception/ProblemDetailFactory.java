package com.kpr.pip.compiler.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

/**
 * Factory producing consistent RFC 7807 ProblemDetail payloads across controllers and security handlers.
 */
@Component
public class ProblemDetailFactory {

    /**
     * Builds an RFC 7807 ProblemDetail with standard errorCode, timestamp, and request path metadata.
     */
    public ProblemDetail build(
        HttpStatus status,
        String errorCode,
        String typeSlug,
        String detail,
        HttpServletRequest request,
        Map<String, String> fieldErrors
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("https://kpr-pip.edu.in/errors/" + typeSlug));
        problem.setTitle(status.getReasonPhrase());
        if (request != null) {
            problem.setInstance(URI.create(request.getRequestURI()));
            problem.setProperty("path", request.getRequestURI());
        }
        problem.setProperty("errorCode", errorCode);
        problem.setProperty("timestamp", Instant.now().toString());
        if (fieldErrors != null && !fieldErrors.isEmpty()) {
            problem.setProperty("errors", fieldErrors);
        }
        return problem;
    }

    /**
     * Builds an RFC 7807 ProblemDetail directly from a {@link CompilerException}.
     */
    public ProblemDetail fromException(CompilerException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = ex instanceof FieldValidationException fve
            ? fve.getFieldErrors()
            : Map.of();
        String slug = ex.getType() != null && ex.getType().getPath() != null
            ? ex.getType().getPath().replaceFirst("^/errors/", "")
            : "compiler-error";
        ProblemDetail detail = build(ex.getStatus(), ex.getErrorCode(), slug, ex.getMessage(), request, fieldErrors);
        if (ex instanceof ExecutionQueueBusyException busyEx) {
            detail.setProperty("retryAfterSeconds", busyEx.getRetryAfterSeconds());
        }
        return detail;
    }
}
