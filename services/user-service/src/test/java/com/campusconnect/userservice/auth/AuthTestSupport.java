package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.support.IntegrationTest;
import com.campusconnect.userservice.university.email.UniversityIdentity;
import com.campusconnect.userservice.user.PhoneNumber;
import com.campusconnect.userservice.user.User;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A signed-up student, and short ways to sign in, refresh and call the API as them. */
abstract class AuthTestSupport extends IntegrationTest {

    static final String EMAIL = "24ceuog001@ddu.ac.in";
    static final String PASSWORD = "correct-horse-42";

    @Autowired
    PasswordEncoder passwordEncoder;

    User createStudent() {
        return users.insert(User.register(EMAIL, UniversityIdentity.student("CE", "24"), "Asha Patel",
                passwordEncoder.encode(PASSWORD), PhoneNumber.of("9876543210")));
    }

    /** A successful login: the access token and the refresh cookie. */
    record Session(String accessToken, Cookie refreshCookie) {
    }

    ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }

    Session signIn() throws Exception {
        return session(login(EMAIL, PASSWORD).andExpect(status().isOk()).andReturn());
    }

    ResultActions refresh(Cookie refreshCookie) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie));
    }

    ResultActions profile(String accessToken) throws Exception {
        return mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    static Session session(MvcResult result) throws Exception {
        String accessToken = JsonPath.read(result.getResponse().getContentAsString(), "$.data.accessToken");
        return new Session(accessToken, result.getResponse().getCookie(RefreshCookie.NAME));
    }

    void setActive(User user, boolean active) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(user.getId())),
                new Update().set("is_active", active), User.class);
    }
}
