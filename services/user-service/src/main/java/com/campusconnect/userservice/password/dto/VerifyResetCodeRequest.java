package com.campusconnect.userservice.password.dto;

import com.campusconnect.userservice.common.text.Emails;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyResetCodeRequest(
        @NotBlank(message = "Enter your university email")
        @Email(message = "Enter a valid email address")
        String email,

        @NotBlank(message = "Enter the 6-digit code from your email")
        @Pattern(regexp = "^\\d{6}$", message = "Enter the 6-digit code from your email")
        String code
) {
    public VerifyResetCodeRequest {
        email = Emails.normalize(email);
        code = code == null ? null : code.trim();
    }
}
