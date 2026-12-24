package com.campusconnect.userservice.registration.dto;

import com.campusconnect.userservice.common.text.Emails;
import com.campusconnect.userservice.user.ValidPhoneNumber;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Enter your name")
        @Size(min = 2, max = 80, message = "Name must be 2-80 characters")
        String name,

        @NotBlank(message = "Enter your university email")
        @Email(message = "Enter a valid email address")
        String email,

        @NotBlank(message = "Enter your mobile number")
        @ValidPhoneNumber
        String phone,

        /* BCrypt ignores everything after 72 bytes, so a longer password would only look stronger (D15). */
        @NotBlank(message = "Enter a password")
        @Size(min = 8, max = 72, message = "Password must be 8-72 characters")
        String password,

        @NotNull(message = "Choose whether you are registering as a student or faculty")
        AccountType accountType
) {

    /** Runs before validation, so every check and lookup sees the normalised values. */
    public RegisterRequest {
        name = name == null ? null : name.trim();
        email = Emails.normalize(email);
    }
}
