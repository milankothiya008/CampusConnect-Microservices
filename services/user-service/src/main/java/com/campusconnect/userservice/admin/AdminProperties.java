package com.campusconnect.userservice.admin;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings from {@code app.admin.*}. The admin's email is {@code app.university.admin-email}.
 *
 * @param name            the admin account's display name
 * @param initialPassword used once, to create the admin account on the very first start; from the
 *                        {@code ADMIN_INITIAL_PASSWORD} environment variable. May be left out afterwards.
 */
@Validated
@ConfigurationProperties("app.admin")
public record AdminProperties(@NotBlank String name, String initialPassword) {

    /** Hides the password when the record is printed or logged. */
    @Override
    public String toString() {
        return "AdminProperties[name=" + name + ", initialPassword=***]";
    }
}
