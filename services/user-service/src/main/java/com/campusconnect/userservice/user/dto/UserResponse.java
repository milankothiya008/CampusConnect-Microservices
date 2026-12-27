package com.campusconnect.userservice.user.dto;

import com.campusconnect.userservice.user.model.Role;
import com.campusconnect.userservice.user.model.Theme;

public record UserResponse(
        String id,
        String name,
        String email,
        Role role,
        String departmentCode,
        String batchCode,
        String avatarUrl,
        String phone,
        boolean active,
        boolean emailPreference,
        Theme theme
) {
}
