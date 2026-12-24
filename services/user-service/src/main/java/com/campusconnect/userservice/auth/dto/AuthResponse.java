package com.campusconnect.userservice.auth.dto;

import com.campusconnect.userservice.user.dto.UserResponse;


public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        UserResponse user
) {
}
