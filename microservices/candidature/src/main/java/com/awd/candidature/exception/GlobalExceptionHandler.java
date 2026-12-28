package com.awd.candidature.exception;

import feign.FeignException;
import feign.codec.DecodeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Returns errors as RFC 7807 "application/problem+json" bodies. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Resource not found", ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflict(ConflictException ex) {
        return problem(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ProblemDetail handleIntegrity(org.springframework.dao.DataIntegrityViolationException ex) {
        return problem(HttpStatus.CONFLICT, "Conflict", "The operation violates a database constraint");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        ProblemDetail pd = problem(HttpStatus.BAD_REQUEST, "Validation failed", "One or more fields are invalid");
        pd.setProperty("errors", errors);
        return pd;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadable(HttpMessageNotReadableException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Malformed request", "Request body is missing or is not valid JSON");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid parameter",
                "Parameter '" + ex.getName() + "' has an invalid value: " + ex.getValue());
    }

    /** The remote service answered 404. */
    @ExceptionHandler(FeignException.NotFound.class)
    public ProblemDetail handleRemoteNotFound(FeignException.NotFound ex) {
        return problem(HttpStatus.NOT_FOUND, "Resource not found", "The remote resource does not exist");
    }

    /** The remote service requires a token: it is missing, expired or invalid. */
    @ExceptionHandler(FeignException.Unauthorized.class)
    public ProblemDetail handleRemoteUnauthorized(FeignException.Unauthorized ex) {
        return problem(HttpStatus.UNAUTHORIZED, "Unauthorized", "A valid Keycloak token is required");
    }

    /** The remote service answered, but its JSON does not match the DTO. */
    @ExceptionHandler(DecodeException.class)
    public ProblemDetail handleDecode(DecodeException ex) {
        log.warn("Unreadable remote response: {}", ex.getMessage());
        return problem(HttpStatus.BAD_GATEWAY, "Bad gateway", "A remote service returned an unreadable response");
    }

    /**
     * Service stopped (RetryableException, a subclass of FeignException), absent from Eureka,
     * or failing with another error.
     */
    @ExceptionHandler(FeignException.class)
    public ProblemDetail handleRemoteUnavailable(FeignException ex) {
        log.warn("Remote call failed: {}", ex.getMessage());
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable",
                "A remote service is unavailable, try again later");
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        return pd;
    }
}
