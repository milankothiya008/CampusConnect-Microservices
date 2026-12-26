package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.registration.dto.ResendVerificationRequest;
import com.campusconnect.userservice.registration.dto.VerifyEmailRequest;
import com.campusconnect.userservice.registration.service.RegistrationService;
import com.campusconnect.userservice.support.Parallel;
import com.campusconnect.userservice.user.model.User;
import java.util.ArrayList;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RegistrationBreakItTest extends RegistrationTestSupport {

    @Autowired
    RegistrationService registrationService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    MongoTemplate mongoTemplate;

    @Test
    void emailAndPhoneAreUniqueInTheDatabase() {
        List<String> uniqueIndexes = new ArrayList<>();
        for (IndexInfo index : mongoTemplate.indexOps(User.class).getIndexInfo()) {
            if (index.isUnique()) {
                uniqueIndexes.add(index.getName());
            }
        }
        assertThat(uniqueIndexes).contains("email", "phone");
    }

    @Test
    void studentCannotRegisterAsFaculty() throws Exception {
        register(STUDENT_EMAIL, "9876543210", "FACULTY")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("EMAIL_NOT_FACULTY_FORMAT"));

        assertThat(redis.keys("reg:pending:*")).as("nothing stored").isEmpty();
        assertThat(mailer.codesFor(STUDENT_EMAIL)).as("no code sent").isEmpty();
    }

    @Test
    void attackerCannotPreHijackTheVictimsAccount() throws Exception {
        Cookie victim = registrationCookieOf(
                register(STUDENT_EMAIL, "9876543210", "STUDENT", "Asha Patel", PASSWORD).andReturn());
        Cookie attacker = registrationCookieOf(
                register(STUDENT_EMAIL, "9123456780", "STUDENT", "Mallory", "attacker-pass-1").andReturn());
        List<String> inbox = mailer.codesFor(STUDENT_EMAIL);
        String victimCode = inbox.get(0);
        String attackerCode = inbox.get(1);

        verify(victim, STUDENT_EMAIL, attackerCode).andExpect(status().isBadRequest());
        verify(attacker, STUDENT_EMAIL, victimCode).andExpect(status().isBadRequest());

        verify(victim, STUDENT_EMAIL, victimCode).andExpect(status().isOk());
        User account = users.findByEmailAndDeletedFalse(STUDENT_EMAIL).orElseThrow();
        assertThat(account.getName()).isEqualTo("Asha Patel");
        assertThat(passwordEncoder.matches(PASSWORD, account.getPasswordHash())).isTrue();
    }

    @Test
    void existingEmailGetsTheSameAnswerButNoCode() throws Exception {
        Cookie first = registerStudent(STUDENT_EMAIL, "9876543210");
        verify(first, STUDENT_EMAIL, mailer.lastCodeFor(STUDENT_EMAIL)).andExpect(status().isOk());

        Cookie second = registrationCookieOf(register(STUDENT_EMAIL, "9123456780", "STUDENT")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value("Check your university email for a 6-digit verification code."))
                .andReturn());

        assertThat(mailer.codesFor(STUDENT_EMAIL)).as("no new code").hasSize(1);
        assertThat(mailer.registrationAttemptNotices()).as("the owner is told").containsExactly(STUDENT_EMAIL);
        verify(second, STUDENT_EMAIL, "123456").andExpect(status().isBadRequest());
    }

    @Test
    void parallelVerificationsCreateExactlyOneAccount() throws Exception {
        Cookie cookie = registerStudent(STUDENT_EMAIL, "9876543210");
        VerifyEmailRequest request = new VerifyEmailRequest(STUDENT_EMAIL, mailer.lastCodeFor(STUDENT_EMAIL));

        long succeeded = Parallel.successes(Parallel.callAtTheSameMoment(8,
                () -> registrationService.verify(cookie.getValue(), request)));

        assertThat(succeeded).isEqualTo(1);
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void parallelResendsSendExactlyOneCode() throws Exception {
        Cookie cookie = registerStudent(STUDENT_EMAIL, "9876543210");
        skipResendCooldown(cookie);

        long succeeded = Parallel.successes(Parallel.callAtTheSameMoment(10,
                () -> registrationService.resend(cookie.getValue(), new ResendVerificationRequest(STUDENT_EMAIL))));

        assertThat(succeeded).isEqualTo(1);
        assertThat(mailer.codesFor(STUDENT_EMAIL)).as("1 from register + 1 resend").hasSize(2);
    }
}
