package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.auth.dto.AuthResponse;
import com.campusconnect.userservice.auth.refreshtoken.IssuedRefreshToken;

public record SignInResult(AuthResponse response, IssuedRefreshToken refreshToken) {
}
