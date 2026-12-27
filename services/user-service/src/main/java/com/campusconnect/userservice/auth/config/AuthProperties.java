package com.campusconnect.userservice.auth.config;

import com.campusconnect.userservice.common.web.CookieSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("app.auth")
public record AuthProperties(
        @NotNull @Valid AccessTokenSettings accessToken,
        @NotNull @Valid RefreshTokenSettings refreshToken,
        @NotNull @Valid LoginAttemptSettings loginAttempts
) {

    public record AccessTokenSettings(
            @NotBlank String issuer,
            @NotBlank String audience,
            @NotNull Duration ttl,
            @NotNull @Valid SigningKey signingKey
    ) {
    }

    public record SigningKey(@NotBlank String id, @NotBlank String privateKey) {

        @Override
        public String toString() {
            return "SigningKey[id=" + id + "]";
        }
    }

    public record RefreshTokenSettings(
            @NotNull Duration ttl,
            @NotNull Duration sessionMaxLifetime,
            @NotNull Duration reuseGracePeriod,
            @NotNull @Valid CookieSettings cookie
    ) {
    }

    public record LoginAttemptSettings(@Min(1) int maxAttempts, @NotNull Duration window) {
    }
}
