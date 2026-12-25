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
        return hex("SHA-256", value);
    }

    /** SHA-1 as 40 hex characters. Only for Cloudinary signatures, which require it; never for passwords or tokens. */
    public static String sha1Hex(String value) {
        return hex("SHA-1", value);
    }

    private static String hex(String algorithm, String value) {
        try {
            byte[] digest = MessageDigest.getInstance(algorithm).digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(algorithm + " is not available", e);
        }
    }
}
