package com.campusconnect.userservice.university;

import com.campusconnect.userservice.support.AccountTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Departments and batches, managed by the admin (SRS R2.1). */
class ReferenceDataAdminTest extends AccountTestSupport {

    /** Codes no seed uses, removed after each test so the seeded data stays as it was. */
    private static final String DEPARTMENT = "ZZ";
    private static final String BATCH = "99";

    @AfterEach
    void removeTestCodes() {
        mongo.remove(Query.query(Criteria.where("code").is(DEPARTMENT)), Department.class);
        mongo.remove(Query.query(Criteria.where("code").is(BATCH)), Batch.class);
    }

    @Test
    void theAdminCreatesADepartmentAndEveryoneSeesIt() throws Exception {
        String admin = adminAccessToken();

        postAs(admin, "/api/v1/admin/departments", "{\"code\": \"zz\", \"name\": \"Zoology\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value(DEPARTMENT)) // stored in upper case
                .andExpect(jsonPath("$.data.active").value(true));

        createStudent();
        getAs(signIn().accessToken(), "/api/v1/departments")
                .andExpect(jsonPath("$.data[*].code", hasItem(DEPARTMENT)));
        assertThat(auditActionsFor(DEPARTMENT)).containsExactly("DEPARTMENT_CREATED");
    }

    @Test
    void codesAreUniqueAndFollowTheEmailFormat() throws Exception {
        String admin = adminAccessToken();

        postAs(admin, "/api/v1/admin/departments", "{\"code\": \"CE\", \"name\": \"Again\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DEPARTMENT_ALREADY_EXISTS"));
        postAs(admin, "/api/v1/admin/departments", "{\"code\": \"C3\", \"name\": \"Digits\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.code").value("The code must be 2-4 letters, e.g. CE"));
        postAs(admin, "/api/v1/admin/batches", "{\"code\": \"2027\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.code").value("The code must be 2 digits, e.g. 27"));
        patchAs(admin, "/api/v1/admin/departments/NOPE", "{\"active\": false}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("DEPARTMENT_NOT_FOUND"));
    }

    @Test
    void anInactiveDepartmentBlocksNewRegistrationsButNotItsMembers() throws Exception {
        String admin = adminAccessToken();
        postAs(admin, "/api/v1/admin/departments", "{\"code\": \"ZZ\", \"name\": \"Zoology\"}");
        createAccount("24zzuog001@ddu.ac.in", "9876543210", "Existing Member");

        patchAs(admin, "/api/v1/admin/departments/zz", "{\"active\": false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        register("24zzuog002@ddu.ac.in", "9876543211")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("DEPARTMENT_NOT_ACTIVE"));
        login("24zzuog001@ddu.ac.in", PASSWORD).andExpect(status().isOk());
        getAs(admin, "/api/v1/departments").andExpect(jsonPath("$.data[*].code", not(hasItem(DEPARTMENT))));
        getAs(admin, "/api/v1/admin/departments").andExpect(jsonPath("$.data[*].code", hasItem(DEPARTMENT)));
        assertThat(mongo.getCollection("audit_events").find(new org.bson.Document("action", "DEPARTMENT_UPDATED"))
                .first().getString("to_state")).isEqualTo("Zoology, inactive");
    }

    @Test
    void batchesWorkTheSameWay() throws Exception {
        String admin = adminAccessToken();

        postAs(admin, "/api/v1/admin/batches", "{\"code\": \"99\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.label").value("Batch 2099"));
        postAs(admin, "/api/v1/admin/batches", "{\"code\": \"99\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("BATCH_ALREADY_EXISTS"));
        patchAs(admin, "/api/v1/admin/batches/99", "{\"label\": \"Class of 2103\", \"active\": false}")
                .andExpect(jsonPath("$.data.label").value("Class of 2103"))
                .andExpect(jsonPath("$.data.active").value(false));

        getAs(admin, "/api/v1/batches").andExpect(jsonPath("$.data[*].code", not(hasItem(BATCH))));
        assertThat(auditActionsFor(BATCH)).containsExactly("BATCH_CREATED", "BATCH_UPDATED");
    }

    private org.springframework.test.web.servlet.ResultActions register(String email, String phone) throws Exception {
        return mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "New Member", "email": "%s", "phone": "%s", "password": "%s", "accountType": "STUDENT"}
                """.formatted(email, phone, PASSWORD)));
    }
}
