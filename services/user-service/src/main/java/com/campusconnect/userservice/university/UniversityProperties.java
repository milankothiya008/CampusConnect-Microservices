package com.campusconnect.userservice.university;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Facts about the university, from {@code app.university.*} in application.yaml.
 *
 * <p>{@code @Validated}: if a value is missing, the service refuses to start ("fail fast"), instead of
 * starting and failing later on the first real request.
 */
@Validated
@ConfigurationProperties("app.university")
public record UniversityProperties(
        @NotBlank String emailDomain,
        /* The one admin account's address; it matches neither the student nor the faculty format. */
        @NotBlank String adminEmail,
        @Min(1) int activeBatchYears,
        @NotEmpty List<@Valid DepartmentSeed> departments
) {

    public record DepartmentSeed(@NotBlank String code, @NotBlank String name) {
    }
}
