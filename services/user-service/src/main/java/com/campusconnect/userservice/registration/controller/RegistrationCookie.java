package com.campusconnect.userservice.registration.controller;

import com.campusconnect.userservice.registration.config.RegistrationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RegistrationCookie {

    public static final String NAME = "cc_reg";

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
