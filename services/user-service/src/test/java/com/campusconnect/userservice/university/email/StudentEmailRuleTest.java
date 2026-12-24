package com.campusconnect.userservice.university.email;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rule only ever sees the local part, already trimmed and lower case. Upper case, spaces and the wrong
 * domain are the job of {@link UniversityEmailPolicy}, so those cases are tested in {@link UniversityEmailPolicyTest}:
 * each class is tested for exactly its own responsibility.
 */
class StudentEmailRuleTest {

    private final StudentEmailRule rule = new StudentEmailRule();

    @ParameterizedTest(name = "{0} -> batch {1}, department {2}")
    @CsvSource({
            "24ceuog001, 24, CE",
            "26cedmo006, 26, CE",
            "23itabc123, 23, IT",
            "25mbaxyz010, 25, MBA",   // 3-letter department
            "24ictdabc999, 24, ICTD", // 4-letter department: the longest allowed
            "21chpqr000, 21, CH",
            "00eeabc001, 00, EE"
    })
    void recognisesStudentAddresses(String localPart, String batchCode, String departmentCode) {
        assertThat(rule.match(localPart)).contains(UniversityIdentity.student(departmentCode, batchCode));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "mrudang.ce",       // faculty format
            "24cuog001",        // 1-letter department
            "24abcdeuog001",    // 5-letter department
            "24ceuo001",        // identity has only 2 letters
            "24ceuog01",        // roll number too short
            "24ceuog0001",      // roll number too long
            "2ceuog001",        // batch has only 1 digit
            "ceuog001",         // no batch
            "24ceu0g001",       // digit inside the letters
            "24ce.uog001",      // punctuation
            "24ceuog001x",      // trailing character
            ""
    })
    void rejectsEverythingElse(String localPart) {
        assertThat(rule.match(localPart)).isEmpty();
    }
}
