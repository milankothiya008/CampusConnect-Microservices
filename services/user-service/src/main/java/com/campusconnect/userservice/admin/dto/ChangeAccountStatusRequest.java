package com.campusconnect.userservice.admin.dto;

import jakarta.validation.constraints.NotNull;

public record ChangeAccountStatusRequest(
        @NotNull(message = "Say whether the account should be active")
        Boolean active
) {
}
