package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.university.email.UniversityIdentity;

record PendingRegistration(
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
