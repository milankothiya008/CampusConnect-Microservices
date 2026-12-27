package com.campusconnect.userservice.registration.config;

import com.campusconnect.userservice.common.web.CookieSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("app.registration")
public record RegistrationProperties(@NotNull Duration pendingTtl, @NotNull @Valid CookieSettings cookie) {
}
