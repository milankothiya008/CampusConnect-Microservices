package com.campusconnect.userservice.common.text;

import java.security.SecureRandom;
import java.util.Base64;

/** Random values that work as a password for one thing: refresh tokens, password-reset sessions. */
public final class SecureTokens {

    private static final int TOKEN_BYTES = 32; // 256 random bits: impossible to guess
    private static final SecureRandom RANDOM = new SecureRandom(); // thread-safe

    private SecureTokens() {
    }

    /** 43 URL-safe characters. Store only its {@link Hashing#sha256Hex hash}. */
    public static String generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
