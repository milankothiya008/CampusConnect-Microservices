package com.campusconnect.userservice.registration.model;

import com.campusconnect.userservice.university.model.UniversityIdentity;

public record PendingRegistration(
        String id,
        String email,
        UniversityIdentity identity,
        String name,
        String passwordHash,
        String phone
) {

    @Override
    public String toString() {
        return "PendingRegistration[id=" + id + ", role=" + identity.role() + "]";
    }
}
