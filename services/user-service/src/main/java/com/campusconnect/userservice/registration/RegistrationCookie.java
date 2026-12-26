package com.campusconnect.userservice.registration;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

@Component
@RequiredArgsConstructor
class RegistrationCookie {

    static final String NAME = "cc_reg";

    private final RegistrationProperties properties;

    ResponseCookie issue(String registrationId) {
        return build(registrationId, properties.pendingTtl());
    }

    ResponseCookie clear() {
        return build("", Duration.ZERO);
    }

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
        return properties.cookie().build(NAME, value, maxAge);
    }
}
