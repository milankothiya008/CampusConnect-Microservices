package com.campusconnect.userservice.support;

import com.campusconnect.userservice.university.model.UniversityIdentity;
import com.campusconnect.userservice.user.model.PhoneNumber;
import com.campusconnect.userservice.user.model.Theme;
import com.campusconnect.userservice.user.model.User;

import java.time.Instant;

public final class TestUsers {

    private TestUsers() {
    }

    public static User verifiedUser(String email, UniversityIdentity identity, String name, String passwordHash,
                                    String phone) {
        User user = new User();
        user.setEmail(email);
        user.setName(name);
        user.setPasswordHash(passwordHash);
        user.setPhone(PhoneNumber.of(phone).value());
        user.setRole(identity.role());
        user.setDepartmentCode(identity.departmentCode());
        user.setBatchCode(identity.batchCode());
        user.setActive(true);
        user.setEmailPreference(true);
        user.setEmailVerifiedAt(Instant.now());
        user.setTheme(Theme.SYSTEM);
        return user;
    }
}
