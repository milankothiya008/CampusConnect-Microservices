package com.campusconnect.userservice.university.service;

import com.campusconnect.userservice.university.model.UniversityIdentity;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class StudentEmailRuleTest {

    private final StudentEmailRule rule = new StudentEmailRule();

    @ParameterizedTest(name = "{0} -> batch {1}, department {2}")
    @CsvSource({
            "24ceuog001, 24, CE",
            "26cedmo006, 26, CE",
            "23itabc123, 23, IT",
            "25mbaxyz010, 25, MBA",
            "24ictdabc999, 24, ICTD",
            "21chpqr000, 21, CH",
            "00eeabc001, 00, EE"
    })
    void recognisesStudentAddresses(String localPart, String batchCode, String departmentCode) {
        assertThat(rule.match(localPart)).contains(UniversityIdentity.student(departmentCode, batchCode));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "mrudang.ce",
            "24cuog001",
            "24abcdeuog001",
            "24ceuo001",
            "24ceuog01",
            "24ceuog0001",
            "2ceuog001",
            "ceuog001",
            "24ceu0g001",
            "24ce.uog001",
            "24ceuog001x",
            ""
    })
    void rejectsEverythingElse(String localPart) {
        assertThat(rule.match(localPart)).isEmpty();
    }
}
