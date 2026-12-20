package com.example.userservice.dto.response;

import com.example.userservice.enums.AccountType;
import com.example.userservice.enums.GlobalRole;

public record UserProfileResponse(
        String id,
        String name,
        String email,
        String phone,
        String avatarUrl,
        AccountType accountType,
        GlobalRole globalRole,
        String departmentCode,
        String batchCode,
        boolean emailVerified,
        boolean active,
        boolean emailPreference
) {
}