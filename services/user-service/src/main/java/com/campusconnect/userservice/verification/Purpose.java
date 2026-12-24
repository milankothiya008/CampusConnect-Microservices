package com.campusconnect.userservice.verification;

import java.util.Locale;

/**
 * What a one-time code is for. Codes of different purposes live under different Redis keys
 * and are hashed with the purpose, so a registration code can never be used to reset a password.
 */
public enum Purpose {
    REGISTRATION,
    PASSWORD_RESET;

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
