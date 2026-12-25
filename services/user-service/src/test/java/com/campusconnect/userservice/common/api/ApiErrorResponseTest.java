package com.campusconnect.userservice.common.api;

import com.campusconnect.userservice.common.error.ErrorCode;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/** Plain unit test: no Spring, no Docker, runs in milliseconds. */
class ApiErrorResponseTest {

    @Test
    void ofFillsInTheFixedFields() {
        ApiErrorResponse error = ApiErrorResponse.of(ErrorCode.UNAUTHENTICATED, "Please sign in.", Map.of(), "/x");

        assertThat(error.success()).isFalse();
        assertThat(error.errorCode()).isEqualTo("UNAUTHENTICATED");
        assertThat(error.timestamp()).isNotNull();
    }

    @Test
    void anErrorThatClaimsSuccessCannotBeBuilt() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                new ApiErrorResponse(true, "UNAUTHENTICATED", "Please sign in.", Map.of(), "/x", Instant.now()));
    }
}
