package com.campusconnect.userservice.admin;

import com.campusconnect.userservice.support.AccountTestSupport;
import com.campusconnect.userservice.user.Role;
import com.campusconnect.userservice.user.User;
import com.campusconnect.userservice.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The bootstrapped admin account (F04 D1) and who may use the admin API. */
class AdminAccountTest extends AccountTestSupport {

    @Autowired
    UserRepository userRepository;

    @Test
    void theAdminIsCreatedOnceAndARestartNeverChangesIt() throws Exception {
        User admin = createAdmin();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.getDepartmentCode()).isNull();

        // The admin changes the password; then the service restarts.
        userRepository.setPasswordHash(admin.getId(), passwordEncoder.encode("changed-by-the-admin-1"));
        createAdmin();

        assertThat(mongo.getCollection("users").countDocuments()).isEqualTo(1);
        login(ADMIN_EMAIL, ADMIN_PASSWORD).andExpect(status().isUnauthorized());
        login(ADMIN_EMAIL, "changed-by-the-admin-1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("ADMIN"));
        assertThat(auditActionsFor(admin.getId())).containsExactly("ADMIN_ACCOUNT_CREATED");
    }

    @Test
    void onlyTheAdminMayUseTheAdminApi() throws Exception {
        createStudent();
        String studentToken = signIn().accessToken();

        getAs(studentToken, "/api/v1/admin/users")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized());
        getAs(adminAccessToken(), "/api/v1/admin/users").andExpect(status().isOk());
    }
}
