package com.campusconnect.userservice.university.model;

import com.campusconnect.userservice.user.model.Role;

import java.util.Objects;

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
