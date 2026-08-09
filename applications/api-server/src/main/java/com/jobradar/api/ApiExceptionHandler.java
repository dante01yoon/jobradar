package com.jobradar.api;

import com.jobradar.identity.EmailAlreadyRegisteredException;
import com.jobradar.identity.InvalidCredentialsException;
import com.jobradar.identity.InvalidRefreshTokenException;
import com.jobradar.identity.InvalidVerificationTokenException;
import com.jobradar.identity.RefreshTokenReuseDetectedException;
import com.jobradar.identity.VerificationRateLimitedException;
import com.jobradar.search.ElasticsearchPostingService.SearchUnavailableException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    private final Clock clock;

    public ApiExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .orElse("Request validation failed");
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message, request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiError> badRequest(
            IllegalArgumentException exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", exception.getMessage(), request);
    }

    @ExceptionHandler(NoSuchElementException.class)
    ResponseEntity<ApiError> notFound(
            NoSuchElementException exception, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, "NOT_FOUND", exception.getMessage(), request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> conflict(
            DataIntegrityViolationException exception, HttpServletRequest request) {
        return error(
                HttpStatus.CONFLICT,
                "CONFLICT",
                "The resource conflicts with existing data",
                request);
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    ResponseEntity<ApiError> emailConflict(
            EmailAlreadyRegisteredException exception, HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", exception.getMessage(), request);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    ResponseEntity<ApiError> invalidCredentials(
            InvalidCredentialsException exception, HttpServletRequest request) {
        return error(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", exception.getMessage(), request);
    }

    @ExceptionHandler(InvalidVerificationTokenException.class)
    ResponseEntity<ApiError> invalidVerification(
            InvalidVerificationTokenException exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_VERIFICATION_TOKEN", exception.getMessage(), request);
    }

    @ExceptionHandler({InvalidRefreshTokenException.class, RefreshTokenReuseDetectedException.class})
    ResponseEntity<ApiError> invalidRefresh(RuntimeException exception, HttpServletRequest request) {
        return error(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", exception.getMessage(), request);
    }

    @ExceptionHandler(VerificationRateLimitedException.class)
    ResponseEntity<ApiError> verificationRateLimited(
            VerificationRateLimitedException exception, HttpServletRequest request) {
        return error(HttpStatus.TOO_MANY_REQUESTS, "VERIFICATION_RATE_LIMITED", exception.getMessage(), request);
    }

    @ExceptionHandler(SearchUnavailableException.class)
    ResponseEntity<ApiError> searchUnavailable(
            SearchUnavailableException exception, HttpServletRequest request) {
        return error(
                HttpStatus.SERVICE_UNAVAILABLE,
                "SEARCH_UNAVAILABLE",
                "Search is temporarily unavailable",
                request);
    }

    private ResponseEntity<ApiError> error(
            HttpStatus status, String code, String message, HttpServletRequest request) {
        Object value = request.getAttribute(CorrelationIdFilter.ATTRIBUTE);
        String correlationId = value instanceof UUID id ? id.toString() : "unavailable";
        return ResponseEntity.status(status)
                .body(new ApiError(
                        clock.instant(),
                        status.value(),
                        code,
                        message == null || message.isBlank() ? status.getReasonPhrase() : message,
                        request.getRequestURI(),
                        correlationId));
    }
}
