package com.campusconnect.userservice.registration;

import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import com.campusconnect.userservice.support.IntegrationTest;
import jakarta.servlet.http.Cookie;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** HTTP helpers shared by the registration tests, so each test reads like the scenario it checks. */
abstract class RegistrationTestSupport extends IntegrationTest {

    static final String STUDENT_EMAIL = "24ceuog001@ddu.ac.in";
    static final String PASSWORD = "correct-horse-42";

    ResultActions register(String email, String phone, String accountType) throws Exception {
        return register(email, phone, accountType, "Asha Patel", PASSWORD);
    }

    ResultActions register(String email, String phone, String accountType, String name, String password)
            throws Exception {
        return mvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s", "email": "%s", "phone": "%s", "password": "%s", "accountType": "%s"}
                        """.formatted(name, email, phone, password, accountType)));
    }

    ResultActions verify(Cookie registrationCookie, String email, String code) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/auth/verify-email")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "code": "%s"}
                        """.formatted(email, code));
        return mvc.perform(registrationCookie == null ? request : request.cookie(registrationCookie));
    }

    ResultActions resend(Cookie registrationCookie, String email) throws Exception {
        return mvc.perform(post("/api/v1/auth/resend-verification")
                .cookie(registrationCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s"}
                        """.formatted(email)));
    }

    /** Registers a student and returns the cc_reg cookie the browser would now hold. */
    Cookie registerStudent(String email, String phone) throws Exception {
        return registrationCookieOf(register(email, phone, "STUDENT").andReturn());
    }

    static Cookie registrationCookieOf(MvcResult result) {
        Cookie cookie = result.getResponse().getCookie(RegistrationCookie.NAME);
        assertThat(cookie).as("cc_reg cookie").isNotNull();
        return cookie;
    }

    /** What a test does instead of waiting 60 seconds: remove the cooldown of this registration. */
    void skipResendCooldown(Cookie registrationCookie) {
        redis.delete("otp:cooldown:registration:" + registrationCookie.getValue());
    }

    static String wrongCodeFor(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }
}
