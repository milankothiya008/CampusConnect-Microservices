package com.campusconnect.userservice.university.email;

import com.campusconnect.userservice.user.Role;

import java.util.Objects;

/**
 * Who a university email address belongs to, as far as the address itself can tell us.
 *
 * @param departmentCode upper case, e.g. {@code "CE"}
 * @param batchCode      two-digit year of admission, e.g. {@code "24"}; only students have one
 */
public record UniversityIdentity(Role role, String departmentCode, String batchCode) {

    public UniversityIdentity {
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(departmentCode, "departmentCode");
        if ((role == Role.STUDENT) != (batchCode != null)) {
            throw new IllegalArgumentException("Students must have a batch, and nobody else may have one");
        }
    }

    public static UniversityIdentity student(String departmentCode, String batchCode) {
        return new UniversityIdentity(Role.STUDENT, departmentCode, batchCode);
    }

    public static UniversityIdentity faculty(String departmentCode) {
        return new UniversityIdentity(Role.FACULTY, departmentCode, null);
    }
}
