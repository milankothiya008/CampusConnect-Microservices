package com.example.userservice.dto.response;

import com.example.userservice.enums.AccountType;
import com.example.userservice.enums.GlobalRole;

public record UserResponse(
        Long id,
        String name,
        String email,
        AccountType accountType,
        GlobalRole globalRole
) {
}