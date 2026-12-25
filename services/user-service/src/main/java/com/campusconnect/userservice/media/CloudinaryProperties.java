package com.campusconnect.userservice.media;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The Cloudinary account that stores profile photos, from {@code app.cloudinary.*} (environment variables
 * CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET).
 *
 * <p>Optional: without it the service still runs, and only photo uploads answer 503 MEDIA_NOT_CONFIGURED.
 */
@ConfigurationProperties("app.cloudinary")
public record CloudinaryProperties(String cloudName, String apiKey, String apiSecret) {

    public boolean isConfigured() {
        return hasText(cloudName) && hasText(apiKey) && hasText(apiSecret);
    }

    /** Hides the secret when the record is printed or logged. */
    @Override
    public String toString() {
        return "CloudinaryProperties[cloudName=" + cloudName + ", apiKey=" + apiKey + ", apiSecret=***]";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
