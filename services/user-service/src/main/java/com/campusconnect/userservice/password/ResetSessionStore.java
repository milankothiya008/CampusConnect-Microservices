package com.campusconnect.userservice.password;

import com.campusconnect.userservice.common.text.Hashing;
import com.campusconnect.userservice.common.text.SecureTokens;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Password-reset sessions in Redis: "this reset token may set a new password for user X" (F03 D2).
 *
 * <p>Key {@code pwreset:session:<sha256(token)>}, value: the user id. Redis deletes it after the TTL.
 * Only the token's hash is stored, like every token in this service.
 */
@Component
@RequiredArgsConstructor
class ResetSessionStore {

    private static final String KEY_PREFIX = "pwreset:session:";

    private final StringRedisTemplate redis;

    /** @return the reset token for the client; it works for {@code ttl} */
    String start(String userId, Duration ttl) {
        String token = SecureTokens.generate();
        redis.opsForValue().set(KEY_PREFIX + Hashing.sha256Hex(token), userId, ttl);
        return token;
    }

    /**
     * Ends the session and returns its user id, or {@code null} if there is none (unknown, expired, used).
     *
     * <p>GETDEL reads and deletes in one atomic step: of two parallel requests with the same token,
     * only one gets the user id. A token works exactly once.
     */
    String finish(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return redis.opsForValue().getAndDelete(KEY_PREFIX + Hashing.sha256Hex(token));
    }
}
