package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.text.Hashing;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Limits password guessing: at most 5 sign-in attempts per email address per 15 minutes (F02 D8).
 * Changing a password (F03) shares the same counter: guessing the current password is guessing too.
 *
 * <p>The count lives in Redis, so it is shared by every instance of user-service (stateless, F01 D16).
 * It is kept per account, for any email string, so it never reveals whether an account exists.
 * Limiting per IP address is the gateway's job, which sees every request first.
 */
@Component
@RequiredArgsConstructor
public class LoginAttemptLimiter {

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> COUNT_ATTEMPT =
            RedisScript.of(new ClassPathResource("redis/count-login-attempt.lua"), List.class);

    private final StringRedisTemplate redis;
    private final AuthProperties properties;

    /** @throws BusinessException {@code TOO_MANY_LOGIN_ATTEMPTS} once the limit is reached */
    public void recordAttempt(String email) {
        AuthProperties.LoginAttemptSettings limit = properties.loginAttempts();
        @SuppressWarnings("unchecked")
        List<Long> result = (List<Long>) redis.execute(COUNT_ATTEMPT, List.of(key(email)),
                String.valueOf(limit.maxAttempts()), String.valueOf(limit.window().toSeconds()));
        boolean allowed = result.get(0) == 1;
        if (!allowed) {
            throw new BusinessException(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS,
                    ErrorCode.TOO_MANY_LOGIN_ATTEMPTS.defaultMessage(),
                    Map.of(BusinessException.RETRY_AFTER_SECONDS, result.get(1)));
        }
    }

    /** A successful sign-in starts the count again. */
    public void reset(String email) {
        redis.delete(key(email));
    }

    private static String key(String email) {
        return "login:attempts:" + Hashing.sha256Hex(email);
    }
}
