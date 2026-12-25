package com.campusconnect.userservice.auth.dto;

import com.campusconnect.userservice.user.dto.UserResponse;

/**
 * Body of a successful login or refresh.
 *
 * <p>The refresh token is deliberately not here: it travels only in the HttpOnly {@code cc_refresh} cookie (F02 D9).
 *
 * @param accessToken      send it as {@code Authorization: Bearer <accessToken>}
 * @param tokenType        always {@code Bearer}
 * @param expiresInSeconds refresh before this runs out
 */
public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user) {
}
