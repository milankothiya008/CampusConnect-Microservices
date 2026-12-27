package com.campusconnect.userservice.university.service;

import com.campusconnect.userservice.university.model.UniversityIdentity;
import com.campusconnect.userservice.user.model.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UniversityEmailPolicyTest {

    private final UniversityEmailPolicy policy =
            new UniversityEmailPolicy("ddu.ac.in", List.of(new StudentEmailRule(), new FacultyEmailRule()));

    @Test
    void studentAddressGivesDepartmentAndBatch() {
        assertThat(policy.identify("24ceuog001@ddu.ac.in"))
                .contains(new UniversityIdentity(Role.STUDENT, "CE", "24"));
    }

    @Test
    void facultyAddressGivesDepartmentOnly() {
        assertThat(policy.identify("mrudang.ce@ddu.ac.in"))
                .contains(new UniversityIdentity(Role.FACULTY, "CE", null));
    }

    @Test
    void inputIsNormalisedFirst() {
        assertThat(policy.identify("  24CEUOG001@DDU.AC.IN ")).isPresent();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "24ceuog001@gmail.com",
            "24ceuog001@mail.ddu.ac.in",
            "24ceuog001@ddu.ac.in.evil.com",
            "admin@ddu.ac.in",
            "24ceuog001",
            ""
    })
    void otherAddressesAreNotRecognised(String email) {
        assertThat(policy.identify(email)).isEmpty();
    }
}
