package com.campusconnect.userservice.password;

import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.text.Hashing;
import com.campusconnect.userservice.password.dto.CompleteResetRequest;
import com.campusconnect.userservice.support.AccountTestSupport;
import com.campusconnect.userservice.support.Parallel;
import com.campusconnect.userservice.user.User;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Forgot password (SRS R1.6): the flow, and what an attacker would try. */
class PasswordResetTest extends AccountTestSupport {

    private static final String NEW_PASSWORD = "new-horse-battery-7";
    private static final String UNKNOWN_EMAIL = "24ceuog999@ddu.ac.in";

    @Autowired
    PasswordService passwordService;

    @Test
    void theWholeResetSetsTheNewPasswordAndEndsEverySession() throws Exception {
        User student = createStudent();
        Session before = signIn();

        requestReset(EMAIL)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.codeExpiresInSeconds").value(600));
        String resetToken = resetTokenFromCode(EMAIL);
        complete(resetToken, NEW_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password changed. Sign in with your new password."));

        login(EMAIL, PASSWORD).andExpect(status().isUnauthorized());
        login(EMAIL, NEW_PASSWORD).andExpect(status().isOk());
        refresh(before.refreshCookie()).andExpect(status().isUnauthorized()); // the old session ended
        profile(before.accessToken()).andExpect(status().isUnauthorized());   // and its access token with it
        assertThat(auditActionsFor(student.getId())).containsExactly("PASSWORD_RESET");
    }

    @Test
    void anEmailWithoutAnAccountGetsTheSameAnswersAndNoEmail() throws Exception {
        createStudent();

        String known = requestReset(EMAIL).andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        String unknown = requestReset(UNKNOWN_EMAIL).andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        assertThat(unknown).isEqualTo(known.replace(EMAIL, UNKNOWN_EMAIL));
        assertThat(mailer.codesFor(UNKNOWN_EMAIL)).isEmpty();

        // Guessing a code: the answer is the same, with or without an account.
        String wrongForKnown = verifyCode(EMAIL, wrongCodeFor(mailer.lastCodeFor(EMAIL)))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        String forUnknown = verifyCode(UNKNOWN_EMAIL, "123456")
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<String>read(forUnknown, "$.errorCode")).isEqualTo(JsonPath.read(wrongForKnown, "$.errorCode"));
        assertThat(JsonPath.<String>read(forUnknown, "$.message")).isEqualTo(JsonPath.read(wrongForKnown, "$.message"));
    }

    @Test
    void fiveWrongCodesEndTheReset() throws Exception {
        createStudent();
        requestReset(EMAIL);
        String code = mailer.lastCodeFor(EMAIL);

        for (int i = 0; i < 5; i++) {
            verifyCode(EMAIL, wrongCodeFor(code))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("VERIFICATION_FAILED"))
                    .andExpect(jsonPath("$.details").doesNotExist()); // no "attempts left": it would reveal an account
        }
        verifyCode(EMAIL, code).andExpect(status().isBadRequest()); // even the right code is dead now
    }

    @Test
    void aResetTokenWorksOnceAndOnlyForFifteenMinutes() throws Exception {
        createStudent();
        String resetToken = resetTokenFor(EMAIL);

        String key = "pwreset:session:" + Hashing.sha256Hex(resetToken);
        assertThat(redis.getExpire(key)).isBetween(890L, 900L);
        assertThat(redis.hasKey("pwreset:session:" + resetToken)).isFalse(); // only the hash is stored

        complete(resetToken, NEW_PASSWORD).andExpect(status().isOk());
        complete(resetToken, "another-password-9")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("RESET_SESSION_EXPIRED"));
    }

    @Test
    void parallelCompletionsWithOneTokenHaveExactlyOneWinner() throws Exception {
        createStudent();
        String resetToken = resetTokenFor(EMAIL);

        List<Object> outcomes = Parallel.callAtTheSameMoment(8, () -> {
            passwordService.completeReset(new CompleteResetRequest(resetToken, NEW_PASSWORD));
            return "changed";
        });

        assertThat(Parallel.successes(outcomes)).isEqualTo(1);
        assertThat(outcomes).filteredOn(outcome -> outcome instanceof ErrorCode)
                .containsOnly(ErrorCode.RESET_SESSION_EXPIRED);
    }

    @Test
    void aResetEndsALockOutCausedBySomeoneGuessing() throws Exception {
        createStudent();
        for (int i = 0; i < 5; i++) {
            login(EMAIL, "guess-" + i);
        }
        login(EMAIL, PASSWORD).andExpect(status().isTooManyRequests());

        complete(resetTokenFor(EMAIL), NEW_PASSWORD).andExpect(status().isOk());

        login(EMAIL, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void aDeactivatedAccountGetsNoCode() throws Exception {
        setActive(createStudent(), false);

        requestReset(EMAIL).andExpect(status().isAccepted());

        assertThat(mailer.codesFor(EMAIL)).isEmpty();
    }

    @Test
    void theNewPasswordMustFollowTheRules() throws Exception {
        createStudent();

        complete(resetTokenFor(EMAIL), "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details.newPassword").value("Password must be 8-72 characters"));
    }

    // --- helpers ----------------------------------------------------------------------------------

    /** Requests a code, then exchanges it for a reset token. */
    private String resetTokenFor(String email) throws Exception {
        requestReset(email).andExpect(status().isAccepted());
        return resetTokenFromCode(email);
    }

    /** Exchanges the code already in the inbox for a reset token. */
    private String resetTokenFromCode(String email) throws Exception {
        String body = verifyCode(email, mailer.lastCodeFor(email))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expiresInSeconds").value(900))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.resetToken");
    }

    private ResultActions requestReset(String email) throws Exception {
        return post("/api/v1/auth/password-reset/request", """
                {"email": "%s"}""".formatted(email));
    }

    private ResultActions verifyCode(String email, String code) throws Exception {
        return post("/api/v1/auth/password-reset/verify", """
                {"email": "%s", "code": "%s"}""".formatted(email, code));
    }

    private ResultActions complete(String resetToken, String newPassword) throws Exception {
        return post("/api/v1/auth/password-reset/complete", """
                {"resetToken": "%s", "newPassword": "%s"}""".formatted(resetToken, newPassword));
    }

    private ResultActions post(String path, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String wrongCodeFor(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }
}
