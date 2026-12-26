package com.campusconnect.userservice.verification;

import java.util.Locale;

public enum Purpose {
    REGISTRATION,
    PASSWORD_RESET;

    String keyName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
