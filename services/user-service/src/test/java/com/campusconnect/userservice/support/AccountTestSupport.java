package com.campusconnect.userservice.support;

import com.campusconnect.userservice.admin.AdminAccountSeeder;
import com.campusconnect.userservice.auth.RefreshCookie;
import com.campusconnect.userservice.university.email.UniversityEmailPolicy;
import com.campusconnect.userservice.university.email.UniversityIdentity;
import com.campusconnect.userservice.user.PhoneNumber;
import com.campusconnect.userservice.user.User;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Accounts in the database, and short ways to sign in and call the API as them. */
public abstract class AccountTestSupport extends IntegrationTest {

    public static final String EMAIL = "24ceuog001@ddu.ac.in";
    public static final String PASSWORD = "correct-horse-42";
    public static final String ADMIN_EMAIL = "admin@ddu.ac.in";
    public static final String ADMIN_PASSWORD = "test-admin-password-1"; // app.admin.initial-password in the tests

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @Autowired
    protected UniversityEmailPolicy emailPolicy;

    @Autowired
    private AdminAccountSeeder adminSeeder;

    @Autowired
    protected JwtDecoder jwtDecoder;

    /** A successful login: the access token and the refresh cookie. */
    public record Session(String accessToken, Cookie refreshCookie) {
    }

    // --- accounts ---------------------------------------------------------------------------------

    protected User createStudent() {
        return createAccount(EMAIL, "9876543210", "Asha Patel");
    }

    /** A verified student or faculty account; the role, department and batch come from the email. */
    protected User createAccount(String email, String phone, String name) {
        UniversityIdentity identity = emailPolicy.identify(email).orElseThrow();
        return users.insert(User.register(email, identity, name, passwordEncoder.encode(PASSWORD), PhoneNumber.of(phone)));
    }

    /** The admin account, created the way the service creates it at startup. */
    protected User createAdmin() {
        adminSeeder.run(null);
        return users.findByEmailAndDeletedFalse(ADMIN_EMAIL).orElseThrow();
    }

    protected String adminAccessToken() throws Exception {
        createAdmin();
        return signIn(ADMIN_EMAIL, ADMIN_PASSWORD).accessToken();
    }

    /**
     * Whether this token's session is in the ended-sessions list, i.e. whether the API gateway will refuse it
     * (F02 D10). user-service only writes the list; the gateway (F07) reads it.
     */
    protected boolean sessionEnded(String accessToken) {
        String sessionId = jwtDecoder.decode(accessToken).getClaimAsString("sid");
        return Boolean.TRUE.equals(redis.hasKey("auth:ended-session:" + sessionId));
    }

    protected void setActive(User user, boolean active) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(user.getId())),
                new Update().set("is_active", active), User.class);
    }

    /** The actions in the audit log for one target, oldest first. */
    protected List<String> auditActionsFor(String targetId) {
        List<String> actions = new ArrayList<>();
        for (Document event : mongo.getCollection("audit_events").find(new Document("target_id", targetId))) {
            actions.add(event.getString("action"));
        }
        return actions;
    }

    // --- HTTP -------------------------------------------------------------------------------------

    protected ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }

    protected Session signIn() throws Exception {
        return signIn(EMAIL, PASSWORD);
    }

    protected Session signIn(String email, String password) throws Exception {
        return session(login(email, password).andExpect(status().isOk()).andReturn());
    }

    protected ResultActions refresh(Cookie refreshCookie) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie));
    }

    protected ResultActions profile(String accessToken) throws Exception {
        return mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(accessToken)));
    }

    protected ResultActions getAs(String accessToken, String path) throws Exception {
        return mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(accessToken)));
    }

    protected ResultActions postAs(String accessToken, String path, String json) throws Exception {
        return mvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected ResultActions patchAs(String accessToken, String path, String json) throws Exception {
        return mvc.perform(patch(path).header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected static String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }

    protected static Session session(MvcResult result) throws Exception {
        String accessToken = JsonPath.read(result.getResponse().getContentAsString(), "$.data.accessToken");
        return new Session(accessToken, result.getResponse().getCookie(RefreshCookie.NAME));
    }
}
