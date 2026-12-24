package com.campusconnect.userservice.common.api;

import com.campusconnect.userservice.common.error.ErrorCode;

import java.util.Map;

/**
 * Body of every error response:
 * {@code {"success": false, "message": "...", "errorCode": "PHONE_ALREADY_IN_USE", "details": {...}}}.
 *
 * <ul>
 *   <li>{@code message} is for people: the React app shows it as is.</li>
 *   <li>{@code errorCode} is for code: the frontend can branch on it, unlike on message text.</li>
 *   <li>{@code details} is optional extra data, e.g. one message per invalid field.</li>
 * </ul>
 */
public record ApiErrorResponse(boolean success, String message, String errorCode, Map<String, Object> details) {

    public static ApiErrorResponse of(ErrorCode errorCode, String message, Map<String, Object> details) {
        return new ApiErrorResponse(false, message, errorCode.name(), details.isEmpty() ? null : details);
    }
}
