package com.campusconnect.userservice.common.error;

import java.util.Map;

/**
 * An expected failure that the client should hear about, such as "wrong code" or "phone already in use".
 *
 * <p>Thrown anywhere in the service; {@link GlobalExceptionHandler} turns it into the error response.
 * Unexpected failures (bugs, a database outage) are never wrapped in this class: they stay ordinary
 * exceptions and become a 500 response.
 */
public class BusinessException extends RuntimeException {

    /** Detail key the error handler also copies into the HTTP {@code Retry-After} header. */
    public static final String RETRY_AFTER_SECONDS = "retryAfterSeconds";

    private final ErrorCode errorCode;
    private final Map<String, Object> details;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.defaultMessage(), Map.of());
    }

    public BusinessException(ErrorCode errorCode, String message) {
        this(errorCode, message, Map.of());
    }

    public BusinessException(ErrorCode errorCode, String message, Map<String, Object> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = Map.copyOf(details);
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public Map<String, Object> details() {
        return details;
    }
}
