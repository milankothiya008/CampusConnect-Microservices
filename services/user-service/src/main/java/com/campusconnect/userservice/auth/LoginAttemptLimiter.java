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

@Component
@RequiredArgsConstructor
public class LoginAttemptLimiter {

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> COUNT_ATTEMPT =
            RedisScript.of(new ClassPathResource("redis/count-login-attempt.lua"), List.class);

    private final StringRedisTemplate redis;
    private final AuthProperties properties;

    public void recordAttempt(String email) {
        AuthProperties.LoginAttemptSettings limit = properties.loginAttempts();
        @SuppressWarnings("unchecked")
        List<Long> result = (List<Long>) redis.execute(COUNT_ATTEMPT, List.of(attemptsKey(email)),
                String.valueOf(limit.maxAttempts()), String.valueOf(limit.window().toSeconds()));
        boolean allowed = result.get(0) == 1;
        if (!allowed) {
            throw new BusinessException(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS,
                    ErrorCode.TOO_MANY_LOGIN_ATTEMPTS.defaultMessage(),
                    Map.of(BusinessException.RETRY_AFTER_SECONDS, result.get(1)));
        }
    }

    public void clearAttempts(String email) {
        redis.delete(attemptsKey(email));
    }

    private static String attemptsKey(String email) {
        return "login:attempts:" + Hashing.sha256Hex(email);
    }
}
