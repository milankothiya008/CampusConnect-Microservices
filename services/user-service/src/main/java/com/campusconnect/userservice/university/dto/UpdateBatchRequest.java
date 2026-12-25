package com.campusconnect.userservice.university.dto;

import jakarta.validation.constraints.Size;

/** Every field is optional: {@code null} means "leave unchanged". Inactive = no new registrations (SRS R2.1). */
public record UpdateBatchRequest(
        @Size(min = 2, max = 40, message = "Label must be 2-40 characters")
        String label,

        Boolean active
) {
    public UpdateBatchRequest {
        label = label == null ? null : label.trim();
    }
}
