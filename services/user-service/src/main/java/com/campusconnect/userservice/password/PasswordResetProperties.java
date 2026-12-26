package com.campusconnect.userservice.password;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("app.password-reset")
public record PasswordResetProperties(@NotNull Duration sessionTtl) {
}
