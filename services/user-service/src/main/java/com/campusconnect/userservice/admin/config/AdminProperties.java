package com.campusconnect.userservice.admin.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.admin")
public record AdminProperties(@NotBlank String name, String initialPassword) {

    @Override
    public String toString() {
        return "AdminProperties[name=" + name + ", initialPassword=***]";
    }
}
