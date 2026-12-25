package com.campusconnect.userservice.common.api;

/**
 * Body of every successful response: {@code {"success": true, "message": "...", "data": {...}}}.
 *
 * <p>One shape for the whole API (F01 decision D11), so a client needs one piece of code to read it.
 * The only exception is {@code 204 No Content}, which has no body at all.
 */
public record ApiResponse<T>(boolean success, String message, T data) {

    public static <T> ApiResponse<T> of(String message, T data) {
        return new ApiResponse<>(true, message, data);
    }
}
