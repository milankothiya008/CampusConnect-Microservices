package com.campusconnect.userservice.auth.model;

public record RefreshTokenRotation(String userId, IssuedRefreshToken nextToken) {
}
