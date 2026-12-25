package com.campusconnect.userservice.password.dto;

import com.campusconnect.userservice.user.ValidPassword;
import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(
        @NotBlank(message = "Enter your current password")
        String currentPassword,

        @ValidPassword
        String newPassword
) {
}
