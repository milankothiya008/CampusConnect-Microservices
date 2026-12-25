package com.campusconnect.userservice.media;

import com.campusconnect.userservice.common.text.Hashing;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.TreeMap;

/**
 * Cloudinary's signatures, with our API secret (which never leaves this service).
 * See https://cloudinary.com/documentation/authentication_signatures and .../response_signatures.
 */
final class CloudinarySigner {

    private CloudinarySigner() {
    }

    /**
     * Signs upload parameters, so the browser can upload straight to Cloudinary, but only with exactly
     * these parameters: SHA-1 of {@code "a=1&b=2"} (sorted by name) followed by the secret, as hex.
     */
    static String sign(Map<String, String> parameters, String apiSecret) {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, String> parameter : new TreeMap<>(parameters).entrySet()) {
            if (!text.isEmpty()) {
                text.append('&');
            }
            text.append(parameter.getKey()).append('=').append(parameter.getValue());
        }
        return Hashing.sha1Hex(text + apiSecret);
    }

    /**
     * Checks the signature Cloudinary put in its upload response. Only Cloudinary knows the secret too,
     * so a match proves that this image really was stored, under this public id and version.
     */
    static boolean isGenuineUpload(String publicId, long version, String signature, String apiSecret) {
        String expected = Hashing.sha1Hex("public_id=" + publicId + "&version=" + version + apiSecret);
        // Constant-time comparison: the time taken reveals nothing about how many characters matched.
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
    }
}
