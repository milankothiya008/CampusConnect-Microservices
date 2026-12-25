package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.common.web.CookieSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Settings from {@code app.registration.*}.
 *
 * @param pendingTtl how long a sign-up waits for its code before it is forgotten
 * @param cookie     how the {@code cc_reg} cookie is sent
 */
@Validated
@ConfigurationProperties("app.registration")
public record RegistrationProperties(@NotNull Duration pendingTtl, @NotNull @Valid CookieSettings cookie) {
}
