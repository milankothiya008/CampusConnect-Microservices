package com.campusconnect.userservice.common.api;

/**
 * Body of every successful response: {@code {"success": true, "message": "...", "data": {...}}}.
 *
 * <p>The same shape the React app already reads from the Node backend, so the frontend can talk to
 * both during the migration without changes (F01 decision D11).
 */
public record ApiResponse<T>(boolean success, String message, T data) {

    public static <T> ApiResponse<T> of(String message, T data) {
        return new ApiResponse<>(true, message, data);
    }
}
