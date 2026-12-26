package com.campusconnect.userservice.auth.refreshtoken;

import java.time.Instant;

public record IssuedRefreshToken(String value, String sessionId, Instant expiresAt) {
}
