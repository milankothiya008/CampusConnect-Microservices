package com.campusconnect.userservice.user.dto;

import com.campusconnect.userservice.user.Role;

public record PublicProfileResponse(
        String id,
        String name,
        Role role,
        String departmentCode,
        String batchCode,
        String avatarUrl
) {
}
