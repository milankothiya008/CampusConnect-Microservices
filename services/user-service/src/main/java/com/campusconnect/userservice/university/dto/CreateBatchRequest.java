package com.campusconnect.userservice.university.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateBatchRequest(
        /* The two-digit admission year that starts every student email (e.g. 24ceuog001). */
        @NotBlank(message = "Enter the batch code")
        @Pattern(regexp = "^\\d{2}$", message = "The code must be 2 digits, e.g. 27")
        String code,

        /* Optional: "Batch 20<code>" if left out. */
        @Size(min = 2, max = 40, message = "Label must be 2-40 characters")
        String label
) {
    public CreateBatchRequest {
        code = code == null ? null : code.trim();
        label = label == null ? null : label.trim();
    }
}
