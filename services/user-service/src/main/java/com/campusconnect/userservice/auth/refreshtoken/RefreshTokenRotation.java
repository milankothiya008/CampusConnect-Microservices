package com.campusconnect.userservice.auth.refreshtoken;

public record RefreshTokenRotation(String userId, IssuedRefreshToken nextToken) {
}
