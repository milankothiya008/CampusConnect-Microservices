package com.campusconnect.userservice.admin;

import com.campusconnect.userservice.support.AccountTestSupport;
import com.campusconnect.userservice.user.model.User;
import org.bson.Document;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserAccountAdminTest extends AccountTestSupport {

    @Test
    void searchFindsPartOfANameOrAnEmailInAnyCase() throws Exception {
        String admin = adminAccessToken();
        createAccount("24ceuog001@ddu.ac.in", "9876543210", "Asha Patel");
        createAccount("24itubs002@ddu.ac.in", "9876543211", "Ravi Shah");
        createAccount("mehta.ce@ddu.ac.in", "9876543212", "Nisha Mehta");

        getAs(admin, "/api/v1/admin/users?search=PATEL")
                .andExpect(jsonPath("$.data.items[*].name", contains("Asha Patel")));
        getAs(admin, "/api/v1/admin/users?search=24itu")
                .andExpect(jsonPath("$.data.items[*].name", contains("Ravi Shah")));
        getAs(admin, "/api/v1/admin/users?search=.*")
                .andExpect(jsonPath("$.data.totalItems").value(0));
        getAs(admin, "/api/v1/admin/users?page=0&size=2")
                .andExpect(jsonPath("$.data.items[*].name", contains("Asha Patel", "CampusConnect Admin")))
                .andExpect(jsonPath("$.data.items[0].phone").doesNotExist())
                .andExpect(jsonPath("$.data.totalItems").value(4))
                .andExpect(jsonPath("$.data.totalPages").value(2));
    }

    @Test
    void filtersNarrowTheListAndCanBeCombined() throws Exception {
        String admin = adminAccessToken();
        createAccount("24ceuog001@ddu.ac.in", "9876543210", "Asha Patel");
        createAccount("24itubs002@ddu.ac.in", "9876543211", "Ravi Shah");
        createAccount("mehta.ce@ddu.ac.in", "9876543212", "Nisha Mehta");
        setActive(createAccount("joshi.it@ddu.ac.in", "9876543213", "Kiran Joshi"), false);

        getAs(admin, "/api/v1/admin/users?role=FACULTY")
                .andExpect(jsonPath("$.data.items[*].name", contains("Kiran Joshi", "Nisha Mehta")));
        getAs(admin, "/api/v1/admin/users?department=ce")
                .andExpect(jsonPath("$.data.items[*].name", contains("Asha Patel", "Nisha Mehta")));
        getAs(admin, "/api/v1/admin/users?role=STUDENT&department=CE&department=IT")
                .andExpect(jsonPath("$.data.items[*].name", contains("Asha Patel", "Ravi Shah")));
        getAs(admin, "/api/v1/admin/users?active=false")
                .andExpect(jsonPath("$.data.items[*].name", contains("Kiran Joshi")));
        getAs(admin, "/api/v1/admin/users?role=FACULTY&active=true&search=MEHTA.CE")
                .andExpect(jsonPath("$.data.items[*].name", contains("Nisha Mehta")));
        getAs(admin, "/api/v1/admin/users?role=ADMIN")
                .andExpect(jsonPath("$.data.items[*].name", contains("CampusConnect Admin")));
    }

    @Test
    void deactivatingSignsTheUserOutEverywhere() throws Exception {
        String admin = adminAccessToken();
        String adminId = createAdmin().getId();
        User student = createStudent();
        Session session = signIn();

        changeStatus(admin, student.getId(), false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Account deactivated."))
                .andExpect(jsonPath("$.data.active").value(false));

        assertThat(sessionEnded(session.accessToken())).isTrue();
        profile(session.accessToken())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_DISABLED"));
        refresh(session.refreshCookie()).andExpect(status().isUnauthorized());
        login(EMAIL, PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_DISABLED"))
                .andExpect(jsonPath("$.message").value("This account has been deactivated. Contact the university admin."));

        Document event = mongo.getCollection("audit_events").find(new Document("target_id", student.getId())).first();
        assertThat(event.getString("action")).isEqualTo("ACCOUNT_DEACTIVATED");
        assertThat(event.getString("actor_id")).isEqualTo(adminId);
        assertThat(event.getString("from_state")).isEqualTo("active");
        assertThat(event.getString("to_state")).isEqualTo("inactive");
    }

    @Test
    void reactivatingLetsTheUserSignInAgainAndRepeatingChangesNothing() throws Exception {
        String admin = adminAccessToken();
        User student = createStudent();

        changeStatus(admin, student.getId(), false).andExpect(status().isOk());
        changeStatus(admin, student.getId(), false).andExpect(status().isOk());
        changeStatus(admin, student.getId(), true).andExpect(jsonPath("$.data.active").value(true));

        login(EMAIL, PASSWORD).andExpect(status().isOk());
        assertThat(auditActionsFor(student.getId())).containsExactly("ACCOUNT_DEACTIVATED", "ACCOUNT_ACTIVATED");
        getAs(admin, "/api/v1/admin/audit-events?targetId=" + student.getId())
                .andExpect(jsonPath("$.data.items[*].action", contains("ACCOUNT_ACTIVATED", "ACCOUNT_DEACTIVATED")));
    }

    @Test
    void theAdminAccountCanNotBeDeactivated() throws Exception {
        String admin = adminAccessToken();

        changeStatus(admin, createAdmin().getId(), false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CANNOT_CHANGE_ADMIN"));
    }

    @Test
    void badInputGetsAClearError() throws Exception {
        String admin = adminAccessToken();

        changeStatus(admin, "no-such-user", false)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("USER_NOT_FOUND"));
        patchAs(admin, "/api/v1/admin/users/x/status", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.active").exists());
        getAs(admin, "/api/v1/admin/users?page=abc")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_PARAMETER"));
        getAs(admin, "/api/v1/admin/users?size=100000")
                .andExpect(jsonPath("$.data.size").value(100));
        getAs(admin, "/api/v1/admin/users?role=PRINCIPAL")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_PARAMETER"));
        getAs(admin, "/api/v1/admin/users?active=maybe")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_PARAMETER"));
    }

    private org.springframework.test.web.servlet.ResultActions changeStatus(String adminToken, String userId,
                                                                           boolean active) throws Exception {
        return patchAs(adminToken, "/api/v1/admin/users/" + userId + "/status", "{\"active\": " + active + "}");
    }
}
