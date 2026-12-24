package com.campusconnect.userservice.auth.dto;

import com.campusconnect.userservice.user.User;



public record RotatedRefreshToken(
        User user,
        String rawRefreshToken
) {
}
