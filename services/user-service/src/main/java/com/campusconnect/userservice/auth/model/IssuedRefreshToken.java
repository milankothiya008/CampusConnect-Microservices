package com.campusconnect.userservice.auth.model;

import java.time.Instant;

public record IssuedRefreshToken(String value, String sessionId, Instant expiresAt) {
}
