package com.example.userservice.dto.response;

import com.example.userservice.entity.User;

public record RotatedRefreshToken(
        User user,
        String rawRefreshToken
) {
}