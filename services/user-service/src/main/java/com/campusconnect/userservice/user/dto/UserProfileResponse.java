package com.campusconnect.userservice.user.dto;

import com.campusconnect.userservice.user.Role;

public record UserProfileResponse(
        String id,
        String name,
        String email,
        String phone,
        String avatarUrl,
        Role role,
        String departmentCode,
        String batchCode,
        boolean active,
        boolean emailPreference
) {
}
