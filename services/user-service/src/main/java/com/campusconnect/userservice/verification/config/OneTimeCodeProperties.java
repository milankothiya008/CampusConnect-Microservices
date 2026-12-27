package com.campusconnect.userservice.verification.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("app.verification")
public record OneTimeCodeProperties(
        @NotNull Duration codeTtl,
        @Min(1) int maxAttempts,
        @NotNull Duration resendCooldown,
        @Min(1) int maxCodesPerHour,
        @NotBlank String hmacSecret
) {
}
