package com.kpr.pip.compiler.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Translates domain, validation, and sandbox failures into RFC 7807 ProblemDetail responses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ProblemDetailFactory problemDetailFactory;

    public GlobalExceptionHandler(ProblemDetailFactory problemDetailFactory) {
        this.problemDetailFactory = problemDetailFactory;
    }

    @ExceptionHandler(ExecutionQueueBusyException.class)
    public ResponseEntity<ProblemDetail> handleQueueBusy(
        ExecutionQueueBusyException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = problemDetailFactory.fromException(ex, request);
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
            .body(problem);
    }

    @ExceptionHandler(CompilerException.class)
    public ResponseEntity<ProblemDetail> handleCompilerException(
        CompilerException ex,
        HttpServletRequest request
    ) {
        return ResponseEntity.status(ex.getStatus()).body(problemDetailFactory.fromException(ex, request));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(
        MethodArgumentNotValidException ex,
        HttpServletRequest request
    ) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_ERROR",
            "validation-error",
            "Request payload validation failed",
            request,
            errors
        );
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler({
        HandlerMethodValidationException.class,
        ConstraintViolationException.class,
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class
    })
    public ResponseEntity<ProblemDetail> handleBadRequest(Exception ex, HttpServletRequest request) {
        String detail = ex instanceof HttpMessageNotReadableException
            ? "Malformed JSON or invalid enum value in request body"
            : ex.getMessage();
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_ERROR",
            "validation-error",
            detail,
            request,
            Map.of()
        );
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(
        AccessDeniedException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.FORBIDDEN,
            "FORBIDDEN_OPERATION",
            "forbidden",
            "You do not have permission to perform this action.",
            request,
            Map.of()
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled compiler-service error at {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        ProblemDetail problem = problemDetailFactory.build(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "INTERNAL_SERVER_ERROR",
            "internal-error",
            "An unexpected error occurred while processing your compiler request.",
            request,
            Map.of()
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }
}
