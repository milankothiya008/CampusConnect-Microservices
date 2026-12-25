package com.campusconnect.userservice.admin.dto;

import com.campusconnect.userservice.user.Role;

import java.time.Instant;

/** What the admin sees in the account list. No phone: the admin doesn't need it to manage accounts (SRS S9). */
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
