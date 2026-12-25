package com.campusconnect.userservice.password;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Settings from {@code app.password-reset.*}.
 *
 * @param sessionTtl how long a correct code lets the user choose a new password (SRS R1.6: 15 minutes)
 */
@Validated
@ConfigurationProperties("app.password-reset")
public record PasswordResetProperties(@NotNull Duration sessionTtl) {
}
