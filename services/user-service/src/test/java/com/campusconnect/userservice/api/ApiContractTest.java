package com.campusconnect.userservice.api;

import com.campusconnect.userservice.support.IntegrationTest;
import com.campusconnect.userservice.university.email.UniversityIdentity;
import com.campusconnect.userservice.user.PhoneNumber;
import com.campusconnect.userservice.user.User;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The promise every client relies on: all endpoints answer in the same shape, for success and for every
 * kind of error, including errors raised by Spring Security before any controller runs.
 */
@Import(ApiContractTest.AdminOnlyController.class)
class ApiContractTest extends IntegrationTest {

    private static final String EMAIL = "24ceuog001@ddu.ac.in";
    private static final String PASSWORD = "correct-horse-42";

    @Autowired
    PasswordEncoder passwordEncoder;

    @BeforeEach
    void createStudent() {
        users.insert(User.register(EMAIL, UniversityIdentity.student("CE", "24"), "Asha Patel",
                passwordEncoder.encode(PASSWORD), PhoneNumber.of("9876543210")));
    }

    @Test
    void loginAndProfileUseTheSuccessEnvelope() throws Exception {
        String token = accessToken();

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());

        mvc.perform(patch("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Asha P\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Asha P"))
                .andExpect(jsonPath("$.data.phone").value("+919876543210"));
    }

    @Test
    void wrongPassword() throws Exception {
        expectError(login("wrong-password"), 401, "INVALID_CREDENTIALS", "/api/v1/auth/login");
    }

    @Test
    void missingOrInvalidToken() throws Exception {
        expectError(mvc.perform(get("/api/v1/users/me")), 401, "UNAUTHENTICATED", "/api/v1/users/me");
        expectError(mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer junk")),
                401, "UNAUTHENTICATED", "/api/v1/users/me");
    }

    @Test
    void signedInButNotAllowed() throws Exception {
        expectError(mvc.perform(get("/test/admin-only").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken())),
                403, "ACCESS_DENIED", "/test/admin-only");
    }

    @Test
    void wrongContentTypeAndBrokenJson() throws Exception {
        expectError(mvc.perform(post("/api/v1/auth/login").contentType(MediaType.TEXT_PLAIN).content("hello")),
                415, "UNSUPPORTED_MEDIA_TYPE", "/api/v1/auth/login");
        expectError(mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{oops")),
                400, "MALFORMED_REQUEST", "/api/v1/auth/login");
    }

    private String accessToken() throws Exception {
        String body = login(PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.user.email").value(EMAIL))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.accessToken");
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(EMAIL, password)));
    }

    private static void expectError(ResultActions response, int status, String errorCode, String path)
            throws Exception {
        response.andExpect(status().is(status))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value(errorCode))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    /** No real endpoint needs a role yet, so the test brings its own. */
    @RestController
    static class AdminOnlyController {

        @PreAuthorize("hasRole('ADMIN')")
        @GetMapping("/test/admin-only")
        String adminOnly() {
            return "secret";
        }
    }
}
