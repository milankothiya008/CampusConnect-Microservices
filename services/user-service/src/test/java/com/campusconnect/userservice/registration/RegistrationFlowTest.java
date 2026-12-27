package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.registration.controller.RegistrationCookie;
import com.campusconnect.userservice.user.model.Role;
import com.campusconnect.userservice.user.model.User;
import org.springframework.test.web.servlet.MvcResult;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RegistrationFlowTest extends RegistrationTestSupport {

    @Autowired
    PasswordEncoder passwordEncoder;

    @Test
    void studentRegistersVerifiesAndCanSignIn() throws Exception {
        MvcResult registered = register(STUDENT_EMAIL, "98765 43210", "STUDENT")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.codeExpiresInSeconds").value(600))
                .andExpect(jsonPath("$.data.resendAvailableInSeconds").value(60))
                .andReturn();
        Cookie cookie = registrationCookieOf(registered);
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(users.count()).as("no account before the email is verified").isZero();

        MvcResult verified = verify(cookie, STUDENT_EMAIL, mailer.lastCodeFor(STUDENT_EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("STUDENT"))
                .andExpect(jsonPath("$.data.departmentCode").value("CE"))
                .andExpect(jsonPath("$.data.batchCode").value("24"))
                .andReturn();
        assertThat(verified.getResponse().getCookie(RegistrationCookie.NAME).getMaxAge())
                .as("cookie deleted after use").isZero();

        User user = users.findByEmailAndDeletedFalse(STUDENT_EMAIL).orElseThrow();
        assertThat(user.getPhone()).isEqualTo("+919876543210");
        assertThat(user.getPasswordHash()).startsWith("{bcrypt}");
        assertThat(passwordEncoder.matches(PASSWORD, user.getPasswordHash())).isTrue();

        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(STUDENT_EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    void facultyRegistersWithoutBatch() throws Exception {
        Cookie cookie = registrationCookieOf(register("mrudang.ce@ddu.ac.in", "9876543211", "FACULTY")
                .andExpect(status().isAccepted())
                .andReturn());

        verify(cookie, "mrudang.ce@ddu.ac.in", mailer.lastCodeFor("mrudang.ce@ddu.ac.in"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value(Role.FACULTY.name()))
                .andExpect(jsonPath("$.data.departmentCode").value("CE"))
                .andExpect(jsonPath("$.data.batchCode").value(nullValue()));
    }

    @Test
    void invalidFieldsAreReportedOneByOne() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details.name").exists())
                .andExpect(jsonPath("$.details.email").exists())
                .andExpect(jsonPath("$.details.phone").exists())
                .andExpect(jsonPath("$.details.password").exists())
                .andExpect(jsonPath("$.details.accountType").exists());

        register(STUDENT_EMAIL, "12345", "STUDENT")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.phone").value("Enter a valid 10-digit Indian mobile number"));

        register(STUDENT_EMAIL, "9876543210", "STUDENT", "Asha Patel", "पासवर्ड".repeat(5))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.password").value("Password is too long"));
    }

    @Test
    void unknownDepartmentAndOldBatchAreRejected() throws Exception {
        register("24xyzabc001@ddu.ac.in", "9876543210", "STUDENT")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("DEPARTMENT_NOT_ACTIVE"));

        register("10ceuog001@ddu.ac.in", "9876543210", "STUDENT")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("BATCH_NOT_ACTIVE"));
    }

    @Test
    void wrongCodesCountDownThenTheCodeStopsWorking() throws Exception {
        Cookie cookie = registerStudent(STUDENT_EMAIL, "9876543210");
        String code = mailer.lastCodeFor(STUDENT_EMAIL);

        for (int attemptsLeft = 4; attemptsLeft >= 1; attemptsLeft--) {
            verify(cookie, STUDENT_EMAIL, wrongCodeFor(code))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.attemptsLeft").value(attemptsLeft));
        }
        verify(cookie, STUDENT_EMAIL, wrongCodeFor(code))
                .andExpect(jsonPath("$.details.attemptsLeft").value(0));

        verify(cookie, STUDENT_EMAIL, code)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VERIFICATION_FAILED"));
        assertThat(users.count()).isZero();
    }

    @Test
    void anInboxGetsAtMostFiveCodesPerHour() throws Exception {
        Cookie cookie = registerStudent(STUDENT_EMAIL, "9876543210");
        for (int i = 0; i < 4; i++) {
            skipResendCooldown(cookie);
            resend(cookie, STUDENT_EMAIL).andExpect(status().isAccepted());
        }

        skipResendCooldown(cookie);
        resend(cookie, STUDENT_EMAIL)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("CODE_LIMIT_REACHED"))
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
        assertThat(mailer.codesFor(STUDENT_EMAIL)).hasSize(5);
    }

    @Test
    void resendIsLimitedAndReplacesTheOldCode() throws Exception {
        Cookie cookie = registerStudent(STUDENT_EMAIL, "9876543210");
        String firstCode = mailer.lastCodeFor(STUDENT_EMAIL);

        resend(cookie, STUDENT_EMAIL)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("RESEND_TOO_SOON"))
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

        skipResendCooldown(cookie);
        resend(cookie, STUDENT_EMAIL).andExpect(status().isAccepted());
        String secondCode = mailer.lastCodeFor(STUDENT_EMAIL);

        if (!secondCode.equals(firstCode)) {
            verify(cookie, STUDENT_EMAIL, firstCode).andExpect(status().isBadRequest());
        }
        verify(cookie, STUDENT_EMAIL, secondCode).andExpect(status().isOk());
    }

    @Test
    void phoneNumberCanBelongToOnlyOneAccount() throws Exception {
        Cookie cookie = registerStudent(STUDENT_EMAIL, "9876543210");
        verify(cookie, STUDENT_EMAIL, mailer.lastCodeFor(STUDENT_EMAIL)).andExpect(status().isOk());

        register("24ceuog002@ddu.ac.in", "+91-98765-43210", "STUDENT")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("PHONE_ALREADY_IN_USE"));
    }
}
