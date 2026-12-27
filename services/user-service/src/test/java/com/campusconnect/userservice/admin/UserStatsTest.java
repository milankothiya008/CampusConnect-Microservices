package com.campusconnect.userservice.admin;

import com.campusconnect.userservice.support.AccountTestSupport;
import com.campusconnect.userservice.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Duration;
import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserStatsTest extends AccountTestSupport {

    private static final String STATS = "/api/v1/admin/stats/users";

    @Test
    void countsStudentsAndFacultyButNotTheAdminOrDeletedAccounts() throws Exception {
        String admin = adminAccessToken();
        createAccount("24ceuog001@ddu.ac.in", "9876543210", "Asha Patel");
        createAccount("24itubs002@ddu.ac.in", "9876543211", "Ravi Shah");
        setActive(createAccount("24meuog003@ddu.ac.in", "9876543212", "Kiran Joshi"), false);
        User facultyFromLastWeek = createAccount("mehta.ce@ddu.ac.in", "9876543213", "Nisha Mehta");
        setField(facultyFromLastWeek, "created_at", Instant.now().minus(Duration.ofDays(7)));
        setField(createAccount("24ceuog004@ddu.ac.in", "9876543214", "Old Account"), "deleted", true);

        getAs(admin, STATS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User statistics loaded."))
                .andExpect(jsonPath("$.data.total").value(4))
                .andExpect(jsonPath("$.data.students").value(3))
                .andExpect(jsonPath("$.data.faculty").value(1))
                .andExpect(jsonPath("$.data.deactivated").value(1))
                .andExpect(jsonPath("$.data.joinedLast24Hours").value(3));
    }

    @Test
    void onlyTheAdminCanSeeThem() throws Exception {
        createStudent();

        getAs(signIn().accessToken(), STATS)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));
        mvc.perform(get(STATS)).andExpect(status().isUnauthorized());
    }

    private void setField(User user, String field, Object value) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(user.getId())), new Update().set(field, value), User.class);
    }
}
