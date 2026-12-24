package com.campusconnect.userservice.verification;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** Settings from {@code app.verification.*}. The service doesn't start if one is missing. */
@Validated
@ConfigurationProperties("app.verification")
public record OneTimeCodeProperties(
        /* How long a code stays valid. */
        @NotNull Duration codeTtl,
        /* Wrong guesses allowed per code, before it is deleted. */
        @Min(1) int maxAttempts,
        /* Minimum time between two codes for the same subject. */
        @NotNull Duration resendCooldown,
        /* Codes per inbox per hour, across all subjects: protects people from being flooded with email. */
        @Min(1) int maxCodesPerHour,
        /* Secret key for hashing codes; comes from the OTP_HMAC_SECRET environment variable. */
        @NotBlank String hmacSecret
) {
}
