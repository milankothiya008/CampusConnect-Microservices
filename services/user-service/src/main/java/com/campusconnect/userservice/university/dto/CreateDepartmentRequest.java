package com.campusconnect.userservice.university.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

public record CreateDepartmentRequest(
        /* 2-4 letters: the part of a university email that names the department (e.g. 24ceuog001). */
        @NotBlank(message = "Enter the department code")
        @Pattern(regexp = "^[A-Za-z]{2,4}$", message = "The code must be 2-4 letters, e.g. CE")
        String code,

        @NotBlank(message = "Enter the department name")
        @Size(min = 2, max = 80, message = "Name must be 2-80 characters")
        String name
) {
    public CreateDepartmentRequest {
        code = code == null ? null : code.trim().toUpperCase(Locale.ROOT);
        name = name == null ? null : name.trim();
    }
}
