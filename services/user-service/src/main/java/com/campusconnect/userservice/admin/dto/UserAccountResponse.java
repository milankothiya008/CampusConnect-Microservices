package com.campusconnect.userservice.admin.dto;

import com.campusconnect.userservice.user.Role;

import java.time.Instant;

public record UserAccountResponse(
        String id,
        String name,
        String email,
        Role role,
        String departmentCode,
        String batchCode,
        boolean active,
        Instant createdAt
) {
}
