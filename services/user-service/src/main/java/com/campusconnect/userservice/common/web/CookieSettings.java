package com.campusconnect.userservice.common.web;

import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseCookie;

import java.time.Duration;

/**
 * How one of our cookies is sent. Shared by the registration cookie (F01) and the refresh-token cookie (F02).
 *
 * <p>Every cookie is {@code HttpOnly}: JavaScript on the page can't read it, so an XSS bug can't steal it.
 *
 * @param path     the browser sends the cookie only to URLs under this path
 * @param secure   {@code true} in production: sent over HTTPS only
 * @param sameSite {@code Strict} or {@code Lax} when the frontend and the API are on the same site, which is what
 *                 stops other websites from making the browser send it (CSRF); {@code None} only if they can't be
 */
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
