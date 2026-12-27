package com.campusconnect.userservice.user;

import com.campusconnect.userservice.support.AccountTestSupport;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PeoplePickerTest extends AccountTestSupport {

    @Test
    void aPickerCanAskForOneRoleAndSomeDepartments() throws Exception {
        createStudent();
        createAccount("24itubs002@ddu.ac.in", "9876543211", "Ravi Patkar");
        createAccount("24meuog003@ddu.ac.in", "9876543212", "Meera Patil");
        createAccount("patel.ce@ddu.ac.in", "9876543213", "Nisha Patel");
        String token = signIn().accessToken();

        getAs(token, "/api/v1/users?name=pat&role=FACULTY")
                .andExpect(jsonPath("$.data.items[*].name", contains("Nisha Patel")));
        getAs(token, "/api/v1/users?name=pat&role=STUDENT&department=CE&department=it")
                .andExpect(jsonPath("$.data.items[*].name", contains("Asha Patel", "Ravi Patkar")));
        getAs(token, "/api/v1/users?name=pat&department=CE,ME")
                .andExpect(jsonPath("$.data.items[*].name", contains("Asha Patel", "Meera Patil", "Nisha Patel")));
        getAs(token, "/api/v1/users?name=pat&department=XX")
                .andExpect(jsonPath("$.data.totalItems").value(0));
    }

    @Test
    void aFullEmailFindsOnePersonWithoutShowingTheEmail() throws Exception {
        createStudent();
        createAccount("24itubs002@ddu.ac.in", "9876543211", "Ravi Shah");
        setActive(createAccount("24itubs003@ddu.ac.in", "9876543212", "Kiran Joshi"), false);
        String token = signIn().accessToken();

        getAs(token, "/api/v1/users?email=24ITUBS002@ddu.ac.in")
                .andExpect(jsonPath("$.data.items[*].name", contains("Ravi Shah")))
                .andExpect(jsonPath("$.data.items[0].email").doesNotExist());
        getAs(token, "/api/v1/users?email=24itubs00").andExpect(jsonPath("$.data.totalItems").value(0));
        getAs(token, "/api/v1/users?name=24itubs").andExpect(jsonPath("$.data.totalItems").value(0));
        getAs(token, "/api/v1/users?email=24itubs003@ddu.ac.in").andExpect(jsonPath("$.data.totalItems").value(0));
    }

    @Test
    void theAdminCanNeverBePicked() throws Exception {
        createStudent();
        createAdmin();
        String token = signIn().accessToken();

        getAs(token, "/api/v1/users?email=admin@ddu.ac.in").andExpect(jsonPath("$.data.totalItems").value(0));
        getAs(token, "/api/v1/users?name=admin&role=ADMIN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_PARAMETER"));
    }

    @Test
    void aSearchNeedsANameOrAnEmailAndAKnownRole() throws Exception {
        createStudent();
        String token = signIn().accessToken();

        getAs(token, "/api/v1/users?role=FACULTY")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.message").value("Enter at least 2 letters of the name, or a full email address."));
        getAs(token, "/api/v1/users?name=as&role=PRINCIPAL")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_PARAMETER"));
    }
}
