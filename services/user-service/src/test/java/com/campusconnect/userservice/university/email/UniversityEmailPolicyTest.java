package com.campusconnect.userservice.university.email;

import com.campusconnect.userservice.user.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain unit test: no Spring, no database, runs in milliseconds. */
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
            "24ceuog001@gmail.com",        // another domain
            "24ceuog001@mail.ddu.ac.in",   // a sub-domain is not the university domain
            "24ceuog001@ddu.ac.in.evil.com",
            "admin@ddu.ac.in",             // neither format: admins are never registered
            "24ceuog001",
            ""
    })
    void otherAddressesAreNotRecognised(String email) {
        assertThat(policy.identify(email)).isEmpty();
    }
}
