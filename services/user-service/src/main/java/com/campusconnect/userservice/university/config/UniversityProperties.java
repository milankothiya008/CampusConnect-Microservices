package com.campusconnect.userservice.university.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@ConfigurationProperties("app.university")
public record UniversityProperties(
        @NotBlank String emailDomain,
        @NotBlank String adminEmail,
        @Min(1) int activeBatchYears,
        @NotEmpty List<@Valid DepartmentSeed> departments
) {

    public record DepartmentSeed(@NotBlank String code, @NotBlank String name) {
    }
}
