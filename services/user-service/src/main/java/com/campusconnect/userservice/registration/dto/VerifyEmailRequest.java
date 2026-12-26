package com.campusconnect.userservice.registration.dto;

import com.campusconnect.userservice.common.util.Emails;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyEmailRequest(
        @NotBlank(message = "Enter your email")
        @Email(message = "Enter a valid email address")
        String email,

        @NotBlank(message = "Enter the 6-digit code from your email")
        @Pattern(regexp = "^\\d{6}$", message = "Enter the 6-digit code from your email")
        String code
) {

    public VerifyEmailRequest {
        email = Emails.normalize(email);
        code = code == null ? null : code.trim();
    }
}
