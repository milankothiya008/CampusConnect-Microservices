package com.campusconnect.userservice.password;

import com.campusconnect.userservice.common.text.Hashing;
import com.campusconnect.userservice.common.text.SecureTokens;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
class ResetSessionStore {

    private static final String KEY_PREFIX = "pwreset:session:";

    private final StringRedisTemplate redis;

    String create(String userId, Duration ttl) {
        String token = SecureTokens.generate();
        redis.opsForValue().set(KEY_PREFIX + Hashing.sha256Hex(token), userId, ttl);
        return token;
    }

    String consume(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return redis.opsForValue().getAndDelete(KEY_PREFIX + Hashing.sha256Hex(token));
    }
}
