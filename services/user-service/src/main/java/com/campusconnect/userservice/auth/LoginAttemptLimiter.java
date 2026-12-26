package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.ratelimit.RateLimitResult;
import com.campusconnect.userservice.common.ratelimit.RateLimiter;
import com.campusconnect.userservice.common.text.Hashing;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class LoginAttemptLimiter {

    private final RateLimiter rateLimiter;
    private final AuthProperties properties;

    public void recordAttempt(String email) {
        AuthProperties.LoginAttemptSettings limit = properties.loginAttempts();
        RateLimitResult result = rateLimiter.tryConsume(attemptsKey(email), limit.maxAttempts(), limit.window());
        if (!result.allowed()) {
            throw new BusinessException(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS,
                    ErrorCode.TOO_MANY_LOGIN_ATTEMPTS.defaultMessage(),
                    Map.of(BusinessException.RETRY_AFTER_SECONDS, result.retryAfterSeconds()));
        }
    }

    public void clearAttempts(String email) {
        rateLimiter.reset(attemptsKey(email));
    }

    private static String attemptsKey(String email) {
        return "login:attempts:" + Hashing.sha256Hex(email);
    }
}
