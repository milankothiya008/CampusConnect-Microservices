package com.campusconnect.userservice.registration.dto;

import com.campusconnect.userservice.user.model.Role;

public enum AccountType {
    STUDENT(Role.STUDENT),
    FACULTY(Role.FACULTY);

    private final Role role;

    AccountType(Role role) {
        this.role = role;
    }

    public Role role() {
        return role;
    }
}
