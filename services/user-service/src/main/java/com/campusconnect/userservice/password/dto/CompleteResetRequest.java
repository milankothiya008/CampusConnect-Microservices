package com.campusconnect.userservice.password.dto;

import com.campusconnect.userservice.user.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;

public record CompleteResetRequest(
        @NotBlank(message = "The reset token is missing. Please start again.")
        String resetToken,

        @ValidPassword
        String newPassword
) {
}
