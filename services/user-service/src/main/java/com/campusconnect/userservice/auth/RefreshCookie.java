package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.auth.refreshtoken.RefreshTokenService.IssuedRefreshToken;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * The {@code cc_refresh} cookie that carries the refresh token (F02 D9).
 *
 * <p>{@code HttpOnly}: page JavaScript can't read it, so an XSS bug can't steal a 7-day session.
 * The path limits it to {@code /api/v1/auth}: it isn't sent with every other API call.
 */
@Component
@RequiredArgsConstructor
public class RefreshCookie {

    public static final String NAME = "cc_refresh";

    private final AuthProperties properties;

    public ResponseCookie issue(IssuedRefreshToken token) {
        Duration untilExpiry = Duration.between(Instant.now(), token.expiresAt());
        return properties.refreshToken().cookie().build(NAME, token.value(), untilExpiry);
    }

    /** Tells the browser to delete the cookie. */
    public ResponseCookie clear() {
        return properties.refreshToken().cookie().build(NAME, "", Duration.ZERO);
    }
}
