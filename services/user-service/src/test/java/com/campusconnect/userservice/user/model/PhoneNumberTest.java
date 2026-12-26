package com.campusconnect.userservice.user.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class PhoneNumberTest {

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = '|', value = {
            "9876543210        | +919876543210",
            "98765 43210       | +919876543210",
            "+91 98765-43210   | +919876543210",
            "+91-9876543210    | +919876543210",
            "(+91) 98765 43210 | +919876543210",
            "919876543210      | +919876543210",
            "09876543210       | +919876543210",
            "6000000000        | +916000000000",
            "9123456789        | +919123456789"
    })
    void normalisesWhatPeopleType(String typed, String expected) {
        assertThat(PhoneNumber.of(typed).value()).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
            "",
            "12345",
            "98765432101",
            "5876543210",
            "+1 9876543210",
            "98765abcde",
            "+91 98765 4321"
    })
    void rejectsAnythingElse(String typed) {
        assertThatIllegalArgumentException().isThrownBy(() -> PhoneNumber.of(typed));
    }

    @Test
    void sameNumberInDifferentFormatsIsEqual() {
        assertThat(PhoneNumber.of("98765 43210")).isEqualTo(PhoneNumber.of("+91-98765-43210"));
    }

    @Test
    void invalidValueCannotBeBuiltThroughTheConstructor() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PhoneNumber("junk"));
    }
}
