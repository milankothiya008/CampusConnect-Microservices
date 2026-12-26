package com.campusconnect.userservice.media.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record ConfirmAvatarRequest(
        @NotNull(message = "The upload's version is missing")
        @Positive(message = "The upload's version is not valid")
        Long version,

        @NotBlank(message = "The upload's signature is missing")
        @Pattern(regexp = "^[0-9a-f]{40}$", message = "The upload's signature is not valid")
        String signature
) {
}
