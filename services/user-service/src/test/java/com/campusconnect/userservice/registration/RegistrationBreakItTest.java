package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.registration.dto.ResendVerificationRequest;
import com.campusconnect.userservice.registration.dto.VerifyEmailRequest;
import com.campusconnect.userservice.user.User;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * "Break it" tests (F01 section 10): each one is an attack or a race that the design must survive.
 * Read the scenario, predict what the old code would have done, then read the assertions.
 */
class RegistrationBreakItTest extends RegistrationTestSupport {

    @Autowired
    RegistrationService registrationService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    MongoTemplate mongoTemplate;

    /**
     * Every "can't happen twice" guarantee ends at these indexes. Spring Data creates them only when
     * spring.data.mongodb.auto-index-creation is true; before F01 it was off, so they never existed.
     */
    @Test
    void emailAndPhoneAreUniqueInTheDatabase() {
        List<String> uniqueIndexes = mongoTemplate.indexOps(User.class).getIndexInfo().stream()
                .filter(IndexInfo::isUnique)
                .map(IndexInfo::getName)
                .toList();
        assertThat(uniqueIndexes).contains("email", "phone");
    }

    /** Old code: the client chose the account type, and any @ddu.ac.in address passed the faculty rule. */
    @Test
    void studentCannotRegisterAsFaculty() throws Exception {
        register(STUDENT_EMAIL, "9876543210", "FACULTY")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("EMAIL_NOT_FACULTY_FORMAT"));

        assertThat(redis.keys("reg:pending:*")).as("nothing stored").isEmpty();
        assertThat(mailer.codesFor(STUDENT_EMAIL)).as("no code sent").isEmpty();
    }

    /**
     * Old code: the attacker's sign-up was saved as the account, and the victim's code activated it,
     * with the attacker's password. Now each sign-up has its own code, bound to its own browser.
     */
    @Test
    void attackerCannotPreHijackTheVictimsAccount() throws Exception {
        Cookie victim = registrationCookieOf(
                register(STUDENT_EMAIL, "9876543210", "STUDENT", "Asha Patel", PASSWORD).andReturn());
        Cookie attacker = registrationCookieOf(
                register(STUDENT_EMAIL, "9123456780", "STUDENT", "Mallory", "attacker-pass-1").andReturn());
        List<String> inbox = mailer.codesFor(STUDENT_EMAIL);
        String victimCode = inbox.get(0);
        String attackerCode = inbox.get(1); // lands in the victim's inbox, never in the attacker's

        // The victim types the newest code from the inbox: it belongs to the attacker's sign-up, so it fails.
        verify(victim, STUDENT_EMAIL, attackerCode).andExpect(status().isBadRequest());
        // The victim's code is useless in the attacker's browser.
        verify(attacker, STUDENT_EMAIL, victimCode).andExpect(status().isBadRequest());

        verify(victim, STUDENT_EMAIL, victimCode).andExpect(status().isOk());
        User account = users.findByEmailAndDeletedFalse(STUDENT_EMAIL).orElseThrow();
        assertThat(account.getName()).isEqualTo("Asha Patel");
        assertThat(passwordEncoder.matches(PASSWORD, account.getPasswordHash())).isTrue();
    }

    /** Account enumeration: "email already registered" would tell an attacker who has an account. */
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

    /** Two verifications with the right code at the same moment must create exactly one account. */
    @Test
    void parallelVerificationsCreateExactlyOneAccount() throws Exception {
        Cookie cookie = registerStudent(STUDENT_EMAIL, "9876543210");
        var request = new VerifyEmailRequest(STUDENT_EMAIL, mailer.lastCodeFor(STUDENT_EMAIL));

        int succeeded = runAtTheSameMoment(8, () -> registrationService.verify(cookie.getValue(), request));

        assertThat(succeeded).isEqualTo(1);
        assertThat(users.count()).isEqualTo(1);
    }

    /** Old code checked the cooldown, then set it: parallel requests all passed and sent several emails. */
    @Test
    void parallelResendsSendExactlyOneCode() throws Exception {
        Cookie cookie = registerStudent(STUDENT_EMAIL, "9876543210");
        skipResendCooldown(cookie);

        int succeeded = runAtTheSameMoment(10,
                () -> registrationService.resend(cookie.getValue(), new ResendVerificationRequest(STUDENT_EMAIL)));

        assertThat(succeeded).isEqualTo(1);
        assertThat(mailer.codesFor(STUDENT_EMAIL)).as("1 from register + 1 resend").hasSize(2);
    }

    /**
     * Starts {@code threads} threads that all wait at a gate, opens the gate, and counts how many calls
     * returned normally. A call that throws BusinessException counts as refused; anything else fails the test.
     */
    private static int runAtTheSameMoment(int threads, Runnable call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch gate = new CountDownLatch(1);
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                results.add(pool.submit(() -> {
                    gate.await();
                    try {
                        call.run();
                        return true;
                    } catch (BusinessException refused) {
                        return false;
                    }
                }));
            }
            gate.countDown();
            int succeeded = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) {
                    succeeded++;
                }
            }
            return succeeded;
        } finally {
            pool.shutdownNow();
        }
    }
}
