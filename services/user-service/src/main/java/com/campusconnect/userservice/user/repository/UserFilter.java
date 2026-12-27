package com.campusconnect.userservice.user.repository;

import com.campusconnect.userservice.user.model.Role;
import lombok.Builder;

import java.util.List;

@Builder
public record UserFilter(
        String nameContains,
        String nameOrEmailContains,
        String email,
        List<Role> roles,
        List<String> departmentCodes,
        Boolean active
) {
}
