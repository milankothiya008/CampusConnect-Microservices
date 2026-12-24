package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.university.email.UniversityIdentity;

/**
 * A sign-up waiting for its email code, kept in Redis for 30 minutes (F01 decision D7).
 * It becomes a {@code User} in MongoDB only when the code is verified.
 *
 * @param id    random id, also the value of the {@code cc_reg} cookie
 * @param phone E.164 form
 */
record PendingRegistration(
        String id,
        String email,
        UniversityIdentity identity,
        String name,
        String passwordHash,
        String phone
) {

    /** A record prints every field by default; never let the password hash reach a log. */
    @Override
    public String toString() {
        return "PendingRegistration[id=" + id + ", role=" + identity.role() + "]";
    }
}
