package com.campusconnect.userservice.common.error;

import com.campusconnect.userservice.common.api.ApiErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Turns every exception into the same JSON error shape ({@link ApiErrorResponse}).
 *
 * <p>Controllers and services never build error responses themselves; they throw, and this one class
 * decides what the client sees.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ApiErrorResponse> handleBusiness(BusinessException exception) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(exception.errorCode().status());
        Object retryAfter = exception.details().get(BusinessException.RETRY_AFTER_SECONDS);
        if (retryAfter != null) {
            response.header(HttpHeaders.RETRY_AFTER, retryAfter.toString());
        }
        return response.body(ApiErrorResponse.of(exception.errorCode(), exception.getMessage(), exception.details()));
    }

    /** {@code @Valid} failed: answer with one message per field, so the form can show each next to its input. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidFields(MethodArgumentNotValidException exception) {
        Map<String, Object> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        String firstMessage = fieldErrors.values().stream()
                .findFirst()
                .map(Object::toString)
                .orElse(ErrorCode.VALIDATION_FAILED.defaultMessage());
        return build(ErrorCode.VALIDATION_FAILED, firstMessage, fieldErrors);
    }

    /** Body is not valid JSON, or a value has the wrong type (e.g. accountType "ADMIN"). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> handleUnreadableBody() {
        return build(ErrorCode.VALIDATION_FAILED, "The request body is not valid.", Map.of());
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ApiErrorResponse> handleAuthentication() {
        return build(ErrorCode.INVALID_CREDENTIALS, ErrorCode.INVALID_CREDENTIALS.defaultMessage(), Map.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiErrorResponse> handleNotFound() {
        return build(ErrorCode.NOT_FOUND, ErrorCode.NOT_FOUND.defaultMessage(), Map.of());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiErrorResponse> handleMethodNotAllowed() {
        return build(ErrorCode.METHOD_NOT_ALLOWED, ErrorCode.METHOD_NOT_ALLOWED.defaultMessage(), Map.of());
    }

    /** Anything else is a bug or an outage: log everything, tell the client nothing internal. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> handleUnexpected(Exception exception) {
        log.error("Unexpected error", exception);
        return build(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.defaultMessage(), Map.of());
    }

    private ResponseEntity<ApiErrorResponse> build(ErrorCode errorCode, String message, Map<String, Object> details) {
        return ResponseEntity.status(errorCode.status()).body(ApiErrorResponse.of(errorCode, message, details));
    }
}
