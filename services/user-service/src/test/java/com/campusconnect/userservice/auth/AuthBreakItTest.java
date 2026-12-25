package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.auth.dto.LoginRequest;
import com.campusconnect.userservice.support.AccountTestSupport;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.text.Hashing;
import com.campusconnect.userservice.support.Parallel;
import com.campusconnect.userservice.user.User;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpHeaders;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** F02 under attack and under races: what a careful attacker or a busy browser would try. */
class AuthBreakItTest extends AccountTestSupport {

    @Autowired
    AuthService authService;

    @Test
    void passwordGuessingIsStoppedAfterFiveAttempts() throws Exception {
        createStudent();
        for (int i = 0; i < 5; i++) {
            login(EMAIL, "guess-" + i).andExpect(status().isUnauthorized());
        }

        // Even the right password is refused now, so a 6th guess learns nothing.
        login(EMAIL, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("TOO_MANY_LOGIN_ATTEMPTS"))
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void aSuccessfulLoginStartsTheCountAgain() throws Exception {
        createStudent();
        for (int i = 0; i < 4; i++) {
            login(EMAIL, "typo-" + i).andExpect(status().isUnauthorized());
        }
        signIn();

        for (int i = 0; i < 5; i++) {
            login(EMAIL, "typo-" + i).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void parallelGuessesCannotSlipPastTheLimit() throws Exception {
        createStudent();

        List<Object> outcomes = Parallel.callAtTheSameMoment(12,
                () -> authService.login(new LoginRequest(EMAIL, "parallel-guess")));

        assertThat(Collections.frequency(outcomes, ErrorCode.INVALID_CREDENTIALS)).isEqualTo(5);
        assertThat(Collections.frequency(outcomes, ErrorCode.TOO_MANY_LOGIN_ATTEMPTS)).isEqualTo(7);
    }

    @Test
    void aStolenTokenUsedAfterTheGracePeriodEndsTheWholeSession() throws Exception {
        createStudent();
        Session original = signIn();
        Session renewed = session(refresh(original.refreshCookie()).andExpect(status().isOk()).andReturn());
        pretendUsedMinutesAgo(original.refreshCookie());

        // The thief replays the old token: refused, and the session is ended for everyone.
        refresh(original.refreshCookie()).andExpect(status().isUnauthorized());
        refresh(renewed.refreshCookie())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void parallelRefreshesWithOneTokenHaveExactlyOneWinner() throws Exception {
        createStudent();
        Cookie cookie = signIn().refreshCookie();

        List<Object> outcomes = Parallel.callAtTheSameMoment(8, () -> authService.refresh(cookie.getValue()));

        assertThat(Parallel.successes(outcomes)).isEqualTo(1);
        assertThat(outcomes).filteredOn(outcome -> outcome instanceof ErrorCode)
                .containsOnly(ErrorCode.INVALID_REFRESH_TOKEN);
        // The losers were second tabs, not thieves: the winner's session goes on.
        AuthService.SignedIn winner = outcomes.stream()
                .filter(AuthService.SignedIn.class::isInstance).map(AuthService.SignedIn.class::cast)
                .findFirst().orElseThrow();
        refresh(new Cookie(RefreshCookie.NAME, winner.refreshToken().value())).andExpect(status().isOk());
    }

    @Test
    void aDisabledAccountCannotRenewItsSession() throws Exception {
        User student = createStudent();
        Session session = signIn();
        setActive(student, false);

        refresh(session.refreshCookie())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REFRESH_TOKEN"));
    }

    private void pretendUsedMinutesAgo(Cookie refreshCookie) {
        mongo.updateFirst(Query.query(Criteria.where("token_hash").is(Hashing.sha256Hex(refreshCookie.getValue()))),
                new Update().set("used_at", Instant.now().minusSeconds(120)), "refresh_tokens");
    }
}
