package com.example.userservice.dto.response;

import com.example.userservice.enums.AccountType;
import com.example.userservice.enums.GlobalRole;

public record UserResponse(
        String id,
        String name,
        String email,
        AccountType accountType,
        GlobalRole globalRole,
        String departmentCode,
        String batchCode,
        String avatarUrl,
        String phone,
        boolean emailVerified,
        boolean active,
        boolean emailPreference
) {}