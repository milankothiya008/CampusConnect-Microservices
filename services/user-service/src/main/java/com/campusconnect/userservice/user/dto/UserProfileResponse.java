package com.campusconnect.userservice.user.dto;

import com.campusconnect.userservice.user.AccountType;
import com.campusconnect.userservice.user.GlobalRole;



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
