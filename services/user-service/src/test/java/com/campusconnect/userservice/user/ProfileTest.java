package com.campusconnect.userservice.user;

import com.campusconnect.userservice.support.AccountTestSupport;
import com.campusconnect.userservice.user.model.Theme;
import com.campusconnect.userservice.user.model.User;
import org.bson.Document;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfileTest extends AccountTestSupport {

    private static final String ME = "/api/v1/users/me";

    @Test
    void theThemeIsSystemUntilTheUserChoosesOne() throws Exception {
        User student = createStudent();
        String token = signIn().accessToken();

        profile(token).andExpect(jsonPath("$.data.theme").value("SYSTEM"));
        patchAs(token, ME, "{\"theme\": \"DARK\"}").andExpect(jsonPath("$.data.theme").value("DARK"));
        patchAs(token, ME, "{\"theme\": \"PURPLE\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));

        assertThat(storedUser(student).getString("theme")).isEqualTo("DARK");
    }

    @Test
    void thePhoneCanBeChangedButNotRemoved() throws Exception {
        createStudent();
        String token = signIn().accessToken();

        patchAs(token, ME, "{\"phone\": \"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.phone").exists());
        patchAs(token, ME, "{\"phone\": null, \"name\": \"Asha P\"}")
                .andExpect(jsonPath("$.data.phone").value("+919876543210"))
                .andExpect(jsonPath("$.data.name").value("Asha P"));
        patchAs(token, ME, "{\"phone\": \"9123456780\"}")
                .andExpect(jsonPath("$.data.phone").value("+919123456780"));
    }

    @Test
    void savingAProfileNeverUndoesAChangeMadeMeanwhile() {
        User student = createStudent();
        User loadedForTheEdit = users.findById(student.getId()).orElseThrow();
        setActive(student, false);

        loadedForTheEdit.setName("Asha P");
        loadedForTheEdit.setTheme(Theme.DARK);
        users.saveProfile(loadedForTheEdit.getId(), loadedForTheEdit.getName(), loadedForTheEdit.getPhone(),
                loadedForTheEdit.isEmailPreference(), loadedForTheEdit.getTheme());

        assertThat(storedUser(student).getBoolean("is_active")).isFalse();
        assertThat(storedUser(student).getString("name")).isEqualTo("Asha P");

        users.save(loadedForTheEdit);
        assertThat(storedUser(student).getBoolean("is_active")).isTrue();
    }

    @Test
    void aPhoneNumberBelongsToOneAccount() throws Exception {
        createStudent();
        createAccount("24itubs002@ddu.ac.in", "9123456780", "Ravi Shah");

        patchAs(signIn().accessToken(), ME, "{\"phone\": \"9123456780\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("PHONE_ALREADY_IN_USE"));
    }

    @Test
    void aPublicProfileShowsNoPrivateDetails() throws Exception {
        createStudent();
        User faculty = createAccount("mehta.it@ddu.ac.in", "9123456780", "Nisha Mehta");
        String token = signIn().accessToken();

        getAs(token, "/api/v1/users/" + faculty.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Nisha Mehta"))
                .andExpect(jsonPath("$.data.role").value("FACULTY"))
                .andExpect(jsonPath("$.data.departmentCode").value("IT"))
                .andExpect(jsonPath("$.data.email").doesNotExist())
                .andExpect(jsonPath("$.data.phone").doesNotExist())
                .andExpect(jsonPath("$.data.theme").doesNotExist());
    }

    @Test
    void theAdminAndDeactivatedAccountsHaveNoPublicProfile() throws Exception {
        createStudent();
        User inactive = createAccount("24itubs002@ddu.ac.in", "9123456780", "Ravi Shah");
        setActive(inactive, false);
        String token = signIn().accessToken();

        getAs(token, "/api/v1/users/" + createAdmin().getId()).andExpect(status().isNotFound());
        getAs(token, "/api/v1/users/" + inactive.getId()).andExpect(status().isNotFound());
        getAs(token, "/api/v1/users/no-such-user")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("USER_NOT_FOUND"));
    }

    @Test
    void searchFindsActiveStudentsAndFacultyByName() throws Exception {
        createStudent();
        createAccount("mehta.it@ddu.ac.in", "9123456780", "Priya Patil");
        setActive(createAccount("24itubs002@ddu.ac.in", "9123456781", "Ravi Patkar"), false);
        createAdmin();
        String token = signIn().accessToken();

        getAs(token, "/api/v1/users?name=PAT")
                .andExpect(jsonPath("$.data.items[*].name", contains("Asha Patel", "Priya Patil")))
                .andExpect(jsonPath("$.data.items[0].email").doesNotExist());
        getAs(token, "/api/v1/users?name=admin").andExpect(jsonPath("$.data.totalItems").value(0));
        getAs(token, "/api/v1/users?name=.*").andExpect(jsonPath("$.data.totalItems").value(0));
        getAs(token, "/api/v1/users?name=a")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_PARAMETER"));
        mvc.perform(get("/api/v1/users?name=asha")).andExpect(status().isUnauthorized());
    }

    private Document storedUser(User user) {
        return mongo.getCollection("users").find(new Document("_id", new org.bson.types.ObjectId(user.getId()))).first();
    }
}
