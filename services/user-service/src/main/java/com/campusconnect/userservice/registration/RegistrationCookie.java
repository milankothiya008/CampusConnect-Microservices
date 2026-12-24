package com.campusconnect.userservice.registration;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * The {@code cc_reg} cookie: ties a pending registration to the browser that started it (F01 decision D7).
 *
 * <p>It holds only a random id. Everything else is in Redis, so it doesn't matter which instance of
 * user-service receives the next request (stateless service, decision D16).
 * {@code HttpOnly}: JavaScript on the page can't read it, so an XSS bug couldn't steal it.
 */
@Component
@RequiredArgsConstructor
class RegistrationCookie {

    static final String NAME = "cc_reg";

    private final RegistrationProperties properties;

    ResponseCookie issue(String registrationId) {
        return build(registrationId, properties.pendingTtl());
    }

    /** Tells the browser to delete the cookie. */
    ResponseCookie clear() {
        return build("", Duration.ZERO);
    }

    /** Ignores anything that isn't one of our ids, so odd input never reaches a Redis key. */
    static String readId(String cookieValue) {
        if (cookieValue == null) {
            return null;
        }
        try {
            return UUID.fromString(cookieValue).toString();
        } catch (IllegalArgumentException notOurs) {
            return null;
        }
    }

    private ResponseCookie build(String value, Duration maxAge) {
        RegistrationProperties.Cookie settings = properties.cookie();
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(settings.secure())
                .sameSite(settings.sameSite())
                .path(settings.path())
                .maxAge(maxAge)
                .build();
    }
}
