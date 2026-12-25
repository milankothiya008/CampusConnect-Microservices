package com.campusconnect.userservice.auth.dto;

import com.campusconnect.userservice.common.text.Emails;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;


public record LoginRequest(

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        String email,

        @NotBlank(message = "Password is required")
        String password

) {

    public LoginRequest {
        email = Emails.normalize(email);
    }
}
