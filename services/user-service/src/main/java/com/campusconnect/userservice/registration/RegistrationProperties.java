package com.campusconnect.userservice.registration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** Settings from {@code app.registration.*}. */
@Validated
@ConfigurationProperties("app.registration")
public record RegistrationProperties(
        /* How long a sign-up waits for its code before it is forgotten. */
        @NotNull Duration pendingTtl,
        @NotNull @Valid Cookie cookie
) {

    /**
     * @param path     sent only to paths under this one; {@code /api} covers both today's {@code /api/v1/auth}
     *                 and the {@code /api/auth} path the gateway will expose
     * @param secure   {@code true} in production (HTTPS only)
     * @param sameSite {@code Lax} locally; {@code None} in production, where the frontend (Vercel) and the
     *                 API (Railway) are different sites and a {@code Lax} or {@code Strict} cookie would not be sent
     */
    public record Cookie(@NotBlank String path, boolean secure, @NotBlank String sameSite) {
    }
}
