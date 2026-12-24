package com.campusconnect.userservice.common.text;

import java.util.Locale;

/** The single definition of "the same email address", used before every lookup and every save. */
public final class Emails {

    private Emails() {
    }

    /** {@code "  24CEUOG001@DDU.ac.in "} becomes {@code "24ceuog001@ddu.ac.in"}; {@code null} stays {@code null}. */
    public static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
