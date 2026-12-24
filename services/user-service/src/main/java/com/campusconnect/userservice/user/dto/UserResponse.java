package com.campusconnect.userservice.user.dto;

import com.campusconnect.userservice.user.AccountType;
import com.campusconnect.userservice.user.GlobalRole;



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
