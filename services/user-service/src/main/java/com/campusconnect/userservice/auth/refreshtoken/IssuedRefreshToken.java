package com.campusconnect.userservice.auth.refreshtoken;

import java.time.Instant;

/**
 * A refresh token as the client receives it, exactly once. We keep only its hash.
 *
 * @param value     the token itself: goes into the {@code cc_refresh} cookie
 * @param sessionId the login this token belongs to; the access token carries it too, as {@code sid} (F02 D10)
 * @param expiresAt when the token stops working, unless it is used before
 */
public record IssuedRefreshToken(String value, String sessionId, Instant expiresAt) {
}
