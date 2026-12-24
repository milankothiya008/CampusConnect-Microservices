package com.campusconnect.userservice.university.email;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * YOUR TURN - Task B (docs/features/F01-user-registration.md, section 9).
 *
 * <p>Add at least 10 rows across the two tables below. Think about the edges: a 2-letter and a 4-letter
 * department, a 5-letter one, too few or too many digits, digits where letters belong, a faculty address.
 *
 * <p>Hint: the rule only ever sees the local part, already trimmed and lower case. Upper case, spaces and the
 * wrong domain are handled by {@link UniversityEmailPolicy}, so those cases belong in
 * {@link UniversityEmailPolicyTest}. Why is that split a good design?
 */
class StudentEmailRuleTest {

    private final StudentEmailRule rule = new StudentEmailRule();

    @ParameterizedTest(name = "{0} -> batch {1}, department {2}")
    @CsvSource({
            "24ceuog001, 24, CE",
            // TODO Task B: add rows
    })
    void recognisesStudentAddresses(String localPart, String batchCode, String departmentCode) {
        assertThat(rule.match(localPart)).contains(UniversityIdentity.student(departmentCode, batchCode));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "mrudang.ce",
            // TODO Task B: add rows
    })
    void rejectsEverythingElse(String localPart) {
        assertThat(rule.match(localPart)).isEmpty();
    }
}
