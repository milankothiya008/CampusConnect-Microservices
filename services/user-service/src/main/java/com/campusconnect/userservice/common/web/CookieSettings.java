package com.campusconnect.userservice.common.web;

import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseCookie;

import java.time.Duration;

public record CookieSettings(@NotBlank String path, boolean secure, @NotBlank String sameSite) {

    public ResponseCookie build(String name, String value, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
