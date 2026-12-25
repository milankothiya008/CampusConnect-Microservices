package com.campusconnect.userservice.common.text;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/** One-way hashing for values we must be able to look up but never read back. */
public final class Hashing {

    private Hashing() {
    }

    /**
     * SHA-256 as 64 hex characters. Used for refresh tokens (stored only as a hash) and for email addresses
     * in Redis key names (so no address appears in Redis tools).
     */
    public static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
