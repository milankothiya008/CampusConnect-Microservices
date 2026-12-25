package com.campusconnect.userservice.admin.dto;

import jakarta.validation.constraints.NotNull;

/** {@code false} deactivates: no sign-in, and every session ends (SRS R2.3). */
public record ChangeAccountStatusRequest(
        @NotNull(message = "Say whether the account should be active")
        Boolean active
) {
}
