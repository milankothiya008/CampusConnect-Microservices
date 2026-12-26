package com.campusconnect.userservice.password;

import com.campusconnect.userservice.auth.RefreshCookie;
import com.campusconnect.userservice.support.AccountTestSupport;
import com.campusconnect.userservice.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Change password while signed in (SRS R1.7). */
class ChangePasswordTest extends AccountTestSupport {

    private static final String NEW_PASSWORD = "new-horse-battery-7";

    @Test
    void thisDeviceStaysSignedInAndEveryOtherDeviceIsSignedOut() throws Exception {
        User student = createStudent();
        Session laptop = signIn();
        Session phone = signIn();

        Session renewed = session(changePassword(phone.accessToken(), PASSWORD, NEW_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(cookie().httpOnly(RefreshCookie.NAME, true))
                .andReturn());

        refresh(laptop.refreshCookie()).andExpect(status().isUnauthorized());
        refresh(phone.refreshCookie()).andExpect(status().isUnauthorized());
        assertThat(sessionEnded(laptop.accessToken())).isTrue(); // the gateway refuses the other devices' tokens
        assertThat(sessionEnded(renewed.accessToken())).isFalse();
        profile(renewed.accessToken()).andExpect(status().isOk());
        refresh(renewed.refreshCookie()).andExpect(status().isOk());
        login(EMAIL, PASSWORD).andExpect(status().isUnauthorized());
        login(EMAIL, NEW_PASSWORD).andExpect(status().isOk());
        assertThat(auditActionsFor(student.getId())).containsExactly("PASSWORD_CHANGED");
    }

    @Test
    void guessingTheCurrentPasswordIsLimitedLikeALogin() throws Exception {
        createStudent();
        String accessToken = signIn().accessToken();

        for (int i = 0; i < 5; i++) {
            changePassword(accessToken, "guess-" + i, NEW_PASSWORD)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_CURRENT_PASSWORD"));
        }
        changePassword(accessToken, PASSWORD, NEW_PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("TOO_MANY_LOGIN_ATTEMPTS"));
    }

    @Test
    void theNewPasswordMustBeDifferentAndFollowTheRules() throws Exception {
        createStudent();
        String accessToken = signIn().accessToken();

        changePassword(accessToken, PASSWORD, PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("PASSWORD_UNCHANGED"));
        changePassword(accessToken, PASSWORD, "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.newPassword").value("Password must be 8-72 characters"));
    }

    @Test
    void needsASignedInUser() throws Exception {
        mvc.perform(post("/api/v1/users/me/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\": \"x\", \"newPassword\": \"new-horse-battery-7\"}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions changePassword(String accessToken, String currentPassword, String newPassword) throws Exception {
        return mvc.perform(post("/api/v1/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword": "%s", "newPassword": "%s"}""".formatted(currentPassword, newPassword)));
    }
}
