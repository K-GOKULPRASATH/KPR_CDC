package com.kpr.pip.analytics.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ProblemDetailFactory problemDetailFactory;

    public GlobalExceptionHandler(ProblemDetailFactory problemDetailFactory) {
        this.problemDetailFactory = problemDetailFactory;
    }

    @ExceptionHandler(SyncCooldownException.class)
    public ResponseEntity<ProblemDetail> handleSyncCooldown(
        SyncCooldownException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = problemDetailFactory.fromAnalyticsException(ex, request);
        return ResponseEntity.status(ex.getStatus())
            .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(problem);
    }

    @ExceptionHandler(AnalyticsException.class)
    public ResponseEntity<ProblemDetail> handleAnalyticsException(
        AnalyticsException ex,
        HttpServletRequest request
    ) {
        return problemResponse(ex.getStatus(), problemDetailFactory.fromAnalyticsException(ex, request));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> handleIllegalArgument(
        IllegalArgumentException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.BAD_REQUEST,
            "invalid-filter-range",
            "Invalid Request Parameter",
            ex.getMessage() != null ? ex.getMessage() : "Invalid request argument.",
            "INVALID_FILTER_RANGE",
            request
        );
        return problemResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationException(
        MethodArgumentNotValidException ex,
        HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.BAD_REQUEST,
            "validation-failed",
            "Validation Failed",
            "One or more request fields failed validation.",
            "VALIDATION_FAILED",
            request,
            fieldErrors
        );
        return problemResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleMalformedRequest(
        HttpMessageNotReadableException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.BAD_REQUEST,
            "malformed-request",
            "Malformed Request",
            "Request body is missing or contains invalid JSON.",
            "MALFORMED_REQUEST",
            request
        );
        return problemResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(
        MethodArgumentTypeMismatchException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.BAD_REQUEST,
            "invalid-uuid",
            "Invalid Request Parameter",
            "Invalid parameter value for '" + ex.getName() + "'.",
            "INVALID_UUID",
            request
        );
        return problemResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrityViolation(
        DataIntegrityViolationException ex,
        HttpServletRequest request
    ) {
        log.warn("Data integrity conflict at {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.CONFLICT,
            "data-integrity-conflict",
            "Data Integrity Conflict",
            "The operation conflicts with an existing record or constraint.",
            "DATA_INTEGRITY_CONFLICT",
            request
        );
        return problemResponse(HttpStatus.CONFLICT, problem);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthenticationException(
        AuthenticationException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.UNAUTHORIZED,
            "unauthorized",
            "Unauthorized",
            "Authentication is required to access this resource.",
            "UNAUTHORIZED",
            request
        );
        return problemResponse(HttpStatus.UNAUTHORIZED, problem);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDeniedException(
        AccessDeniedException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.FORBIDDEN,
            "access-denied",
            "Access Denied",
            "You do not have permission to access this resource.",
            "ACCESS_DENIED",
            request
        );
        return problemResponse(HttpStatus.FORBIDDEN, problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpectedException(
        Exception ex,
        HttpServletRequest request
    ) {
        if (ex instanceof ErrorResponse errorResponse) {
            HttpStatus resolved = HttpStatus.resolve(errorResponse.getStatusCode().value());
            if (resolved != null && resolved.is4xxClientError()) {
                ProblemDetail body = errorResponse.getBody();
                String title = body.getTitle() != null ? body.getTitle() : resolved.getReasonPhrase();
                String detail = body.getDetail() != null ? body.getDetail() : resolved.getReasonPhrase();
                String typeSuffix = resolved.name().toLowerCase(Locale.ROOT).replace('_', '-');
                ProblemDetail problem = problemDetailFactory.build(
                    resolved,
                    typeSuffix,
                    title,
                    detail,
                    resolved.name(),
                    request
                );
                return problemResponse(resolved, problem);
            }
        }

        log.error("Unhandled internal error at {}", request.getRequestURI(), ex);
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "internal-error",
            "Internal Server Error",
            "An unexpected internal error occurred.",
            "INTERNAL_ERROR",
            request
        );
        return problemResponse(HttpStatus.INTERNAL_SERVER_ERROR, problem);
    }

    private ResponseEntity<ProblemDetail> problemResponse(HttpStatus status, ProblemDetail problem) {
        return ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(problem);
    }
}
