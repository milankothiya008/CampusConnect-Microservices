package com.campusconnect.userservice.registration.dto;

import com.campusconnect.userservice.user.Role;
import com.campusconnect.userservice.user.User;

public record RegisteredUser(String id, String name, String email, Role role, String departmentCode, String batchCode) {

    public static RegisteredUser from(User user) {
        return new RegisteredUser(user.getId(), user.getName(), user.getEmail(), user.getRole(),
                user.getDepartmentCode(), user.getBatchCode());
    }
}
