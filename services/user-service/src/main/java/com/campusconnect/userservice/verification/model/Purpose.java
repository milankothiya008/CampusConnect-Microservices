package com.campusconnect.userservice.verification.model;

import java.util.Locale;

public enum Purpose {
    REGISTRATION,
    PASSWORD_RESET;

    public String keyName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
