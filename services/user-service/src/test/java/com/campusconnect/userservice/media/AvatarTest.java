package com.campusconnect.userservice.media;

import com.campusconnect.userservice.common.text.Hashing;
import com.campusconnect.userservice.support.AccountTestSupport;
import com.campusconnect.userservice.user.User;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Profile photos through signed Cloudinary uploads (SRS R1.8, S6). Cloudinary itself is never called. */
class AvatarTest extends AccountTestSupport {

    private static final String SECRET = "test-cloudinary-secret"; // app.cloudinary.api-secret in the tests
    private static final long VERSION = 1712345678L;

    @Test
    void theTicketAllowsOnlyAnImageOfThisUserWithTheseSettings() throws Exception {
        User student = createStudent();

        String body = postAs(signIn().accessToken(), "/api/v1/users/me/avatar/upload-ticket", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.uploadUrl").value("https://api.cloudinary.com/v1_1/test-cloud/image/upload"))
                .andExpect(jsonPath("$.data.expiresInSeconds").value(3600))
                .andExpect(jsonPath("$.data.fields.public_id").value("campusconnect/avatars/" + student.getId()))
                .andExpect(jsonPath("$.data.fields.allowed_formats").value("jpg,png,webp"))
                .andExpect(jsonPath("$.data.fields.transformation").value("c_limit,h_1024,w_1024"))
                .andExpect(jsonPath("$.data.fields.api_key").value("111111111111111"))
                .andReturn().getResponse().getContentAsString();

        Map<String, String> returned = JsonPath.read(body, "$.data.fields");
        Map<String, String> fields = new TreeMap<>(returned);
        String signature = fields.remove("signature");
        fields.remove("api_key"); // Cloudinary doesn't sign the key itself
        assertThat(signature).isEqualTo(CloudinarySigner.sign(fields, SECRET));
        assertThat(body).doesNotContain(SECRET);
    }

    @Test
    void aGenuineUploadBecomesTheProfilePhoto() throws Exception {
        User student = createStudent();
        String token = signIn().accessToken();

        confirm(token, VERSION, cloudinarySignature("campusconnect/avatars/" + student.getId(), VERSION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").value("https://res.cloudinary.com/test-cloud/image/upload/"
                        + "c_fill,g_face,h_256,w_256/f_auto,q_auto/v1712345678/campusconnect/avatars/" + student.getId()));
        profile(token).andExpect(jsonPath("$.data.avatarUrl").isNotEmpty());
    }

    @Test
    void aForgedUploadOrAnotherUsersUploadIsRefused() throws Exception {
        createStudent();
        User other = createAccount("24itubs002@ddu.ac.in", "9123456780", "Ravi Shah");
        String token = signIn().accessToken();

        confirm(token, VERSION, cloudinarySignature("campusconnect/avatars/" + other.getId(), VERSION))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_UPLOAD"));
        confirm(token, VERSION, "0".repeat(40)).andExpect(jsonPath("$.errorCode").value("INVALID_UPLOAD"));
        confirm(token, VERSION, "not-a-signature")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.signature").value("The upload's signature is not valid"));
    }

    @Test
    void removingThePhotoClearsItAndDeletesTheImage() throws Exception {
        User student = createStudent();
        String token = signIn().accessToken();
        confirm(token, VERSION, cloudinarySignature("campusconnect/avatars/" + student.getId(), VERSION));

        mvc.perform(delete("/api/v1/users/me/avatar").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").doesNotExist());

        assertThat(imageStorage.deleted()).containsExactly("campusconnect/avatars/" + student.getId());
    }

    /** What Cloudinary puts in its upload response (https://cloudinary.com/documentation/response_signatures). */
    private static String cloudinarySignature(String publicId, long version) {
        return Hashing.sha1Hex("public_id=" + publicId + "&version=" + version + SECRET);
    }

    private ResultActions confirm(String token, long version, String signature) throws Exception {
        return mvc.perform(put("/api/v1/users/me/avatar")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"version\": " + version + ", \"signature\": \"" + signature + "\"}"));
    }
}
