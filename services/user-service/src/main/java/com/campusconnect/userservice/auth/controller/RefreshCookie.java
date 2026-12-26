package com.campusconnect.userservice.auth.controller;

import com.campusconnect.userservice.auth.config.AuthProperties;
import com.campusconnect.userservice.auth.model.IssuedRefreshToken;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
@RequiredArgsConstructor
public class RefreshCookie {

    public static final String NAME = "cc_refresh";

    private final AuthProperties properties;

    public ResponseCookie issue(IssuedRefreshToken token) {
        Duration untilExpiry = Duration.between(Instant.now(), token.expiresAt());
        return properties.refreshToken().cookie().build(NAME, token.value(), untilExpiry);
    }

    public ResponseCookie clear() {
        return properties.refreshToken().cookie().build(NAME, "", Duration.ZERO);
    }
}
