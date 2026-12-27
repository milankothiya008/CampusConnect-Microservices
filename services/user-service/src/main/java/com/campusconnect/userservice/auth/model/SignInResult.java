package com.campusconnect.userservice.auth.model;

import com.campusconnect.userservice.auth.dto.AuthResponse;

public record SignInResult(AuthResponse response, IssuedRefreshToken refreshToken) {
}
