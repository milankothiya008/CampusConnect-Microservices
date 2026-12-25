package com.campusconnect.userservice.common.api;

import com.campusconnect.userservice.common.error.ErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

/**
 * Body of every error response (F01 decision D11):
 * <pre>{@code
 * {
 *   "success": false,
 *   "errorCode": "VALIDATION_FAILED",
 *   "message": "Some fields are invalid.",
 *   "details": { "phone": "Enter a valid 10-digit Indian mobile number" },
 *   "path": "/api/v1/auth/register",
 *   "timestamp": "2026-12-25T08:30:00Z"
 * }
 * }</pre>
 *
 * @param errorCode for code: stable, so a client can branch on it
 * @param message   for people: may be reworded at any time, so clients must never compare it
 * @param details   extra data, e.g. one message per invalid field; left out of the JSON when there is none
 * @param path      which request failed; together with {@code timestamp} it finds the matching log line
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiErrorResponse(
        boolean success,
        String errorCode,
        String message,
        Map<String, Object> details,
        String path,
        Instant timestamp
) {

    /**
     * Runs on every construction, including {@code new ApiErrorResponse(...)} called directly,
     * so an error response that says {@code "success": true} can't exist. Build one with {@link #of}.
     */
    public ApiErrorResponse {
        if (success) {
            throw new IllegalArgumentException("An error response must have success = false");
        }
    }

    public static ApiErrorResponse of(ErrorCode errorCode, String message, Map<String, Object> details, String path) {
        return new ApiErrorResponse(false, errorCode.name(), message, details, path, Instant.now());
    }
}
