package com.campusconnect.userservice.password.dto;

/**
 * Proof that the code was right. Send {@code resetToken} with the new password.
 *
 * <p>In the body, never in a URL: URLs end up in browser history, server logs and Referer headers (SRS R1.6).
 */
public record ResetSession(String resetToken, long expiresInSeconds) {
}
