package com.campusconnect.userservice.common.error;

import com.campusconnect.userservice.common.api.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;
import java.util.TreeMap;

/**
 * Turns every exception into the same JSON error shape ({@link ApiErrorResponse}).
 *
 * <p>Controllers and services never build error responses themselves; they throw, and this one class
 * decides what the client sees. Errors raised by Spring Security before a controller runs arrive here
 * too, through {@link SecurityErrorHandler}.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // --- Our own rules ----------------------------------------------------------------------------

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ApiErrorResponse> handleBusiness(BusinessException exception, HttpServletRequest request) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(exception.errorCode().status());
        Object retryAfter = exception.details().get(BusinessException.RETRY_AFTER_SECONDS);
        if (retryAfter != null) {
            response.header(HttpHeaders.RETRY_AFTER, retryAfter.toString());
        }
        return response.body(ApiErrorResponse.of(
                exception.errorCode(), exception.getMessage(), exception.details(), request.getRequestURI()));
    }

    // --- The request itself is wrong --------------------------------------------------------------

    /** {@code @Valid} failed: one message per field, so a form can show each next to its input. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidFields(MethodArgumentNotValidException exception,
                                                         HttpServletRequest request) {
        Map<String, Object> fieldErrors = new TreeMap<>(); // sorted: the same mistake gives the same answer
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        ErrorCode errorCode = ErrorCode.VALIDATION_FAILED;
        return ResponseEntity.status(errorCode.status()).body(ApiErrorResponse.of(
                errorCode, errorCode.defaultMessage(), fieldErrors, request.getRequestURI()));
    }

    /** Body is not valid JSON, or a value has the wrong type (e.g. accountType "ADMIN"). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> handleUnreadableBody(HttpServletRequest request) {
        return respond(ErrorCode.MALFORMED_REQUEST, request);
    }

    /** A query parameter is missing, or has the wrong type (e.g. {@code ?page=abc}). */
    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ApiErrorResponse> handleInvalidParameter(HttpServletRequest request) {
        return respond(ErrorCode.INVALID_PARAMETER, request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiErrorResponse> handleUnsupportedMediaType(HttpServletRequest request) {
        return respond(ErrorCode.UNSUPPORTED_MEDIA_TYPE, request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiErrorResponse> handleMethodNotAllowed(HttpServletRequest request) {
        return respond(ErrorCode.METHOD_NOT_ALLOWED, request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiErrorResponse> handleNotFound(HttpServletRequest request) {
        return respond(ErrorCode.NOT_FOUND, request);
    }

    // --- Security ---------------------------------------------------------------------------------

    /** 401: no access token, or one that is invalid or expired. The client should refresh, or sign in again. */
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ApiErrorResponse> handleNotSignedIn(HttpServletRequest request) {
        return respond(ErrorCode.UNAUTHENTICATED, request);
    }

    /** 403: we know who you are, but your role doesn't allow this. */
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiErrorResponse> handleAccessDenied(HttpServletRequest request) {
        return respond(ErrorCode.ACCESS_DENIED, request);
    }

    // --- Everything else --------------------------------------------------------------------------

    /** A bug or an outage: log everything, tell the client nothing internal. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), exception);
        return respond(ErrorCode.INTERNAL_ERROR, request);
    }

    private static ResponseEntity<ApiErrorResponse> respond(ErrorCode errorCode, HttpServletRequest request) {
        return ResponseEntity.status(errorCode.status()).body(ApiErrorResponse.of(
                errorCode, errorCode.defaultMessage(), Map.of(), request.getRequestURI()));
    }
}
