package com.campusconnect.userservice.university.dto;

import jakarta.validation.constraints.Size;

public record UpdateDepartmentRequest(
        @Size(min = 2, max = 80, message = "Name must be 2-80 characters")
        String name,

        Boolean active
) {
    public UpdateDepartmentRequest {
        name = name == null ? null : name.trim();
    }
}
