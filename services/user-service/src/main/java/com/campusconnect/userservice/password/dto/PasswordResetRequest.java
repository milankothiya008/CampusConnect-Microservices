package com.campusconnect.userservice.password.dto;

import com.campusconnect.userservice.common.util.Emails;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record PasswordResetRequest(
        @NotBlank(message = "Enter your university email")
        @Email(message = "Enter a valid email address")
        String email
) {
    public PasswordResetRequest {
        email = Emails.normalize(email);
    }
}
