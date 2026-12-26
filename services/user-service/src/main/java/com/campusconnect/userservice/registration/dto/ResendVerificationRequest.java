package com.campusconnect.userservice.registration.dto;

import com.campusconnect.userservice.common.util.Emails;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ResendVerificationRequest(
        @NotBlank(message = "Enter your email")
        @Email(message = "Enter a valid email address")
        String email
) {

    public ResendVerificationRequest {
        email = Emails.normalize(email);
    }
}
