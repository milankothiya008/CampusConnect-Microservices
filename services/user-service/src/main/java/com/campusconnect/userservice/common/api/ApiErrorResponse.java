package com.campusconnect.userservice.common.api;

import com.campusconnect.userservice.common.error.ErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiErrorResponse(
        boolean success,
        String errorCode,
        String message,
        Map<String, Object> details,
        String path,
        Instant timestamp
) {

    public ApiErrorResponse {
        if (success) {
            throw new IllegalArgumentException("An error response must have success = false");
        }
    }

    public static ApiErrorResponse of(ErrorCode errorCode, String message, Map<String, Object> details, String path) {
        return new ApiErrorResponse(false, errorCode.name(), message, details, path, Instant.now());
    }
}
