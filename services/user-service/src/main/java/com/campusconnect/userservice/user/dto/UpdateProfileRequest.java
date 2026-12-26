package com.campusconnect.userservice.user.dto;

import com.campusconnect.userservice.user.model.Theme;
import com.campusconnect.userservice.user.validation.ValidPhoneNumber;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(min = 2, max = 80, message = "Name must be 2-80 characters")
        String name,

        @ValidPhoneNumber
        String phone,

        Boolean emailPreference,

        Theme theme
) {

    public UpdateProfileRequest {
        if (name != null) {
            name = name.trim();
        }
    }
}
