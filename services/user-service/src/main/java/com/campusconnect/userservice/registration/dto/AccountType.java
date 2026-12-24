package com.campusconnect.userservice.registration.dto;

import com.campusconnect.userservice.user.Role;

/**
 * What the sign-up form says the person is. Only used to pick the right error message
 * ("this is not a student email"): the stored role always comes from the email address (F01 decision D2).
 *
 * <p>There is no ADMIN value, so "register as admin" can't even be expressed in a request.
 */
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
