package com.campusconnect.userservice.auth.refreshtoken;

import com.campusconnect.userservice.auth.AuthProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * Sessions that have ended: sign-out, sign-out everywhere, a password change or reset, a deactivated account,
 * a stolen refresh token (F02 D10). Their access tokens are refused from that moment, on every instance.
 *
 * <p>Key {@code auth:ended-session:<sessionId>} in Redis. It only has to live as long as the session's last
 * access token could; after that the token has expired anyway, and Redis deletes the key by itself.
 * So the list stays tiny, whatever the number of users.
 */
@Component
@RequiredArgsConstructor
public class EndedSessions {

    private static final String KEY_PREFIX = "auth:ended-session:";
    /** Spring accepts a token up to 60 seconds after its {@code exp} (clock tolerance): keep the key that much longer. */
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(60);

    private final StringRedisTemplate redis;
    private final AuthProperties properties;

    void addAll(List<String> sessionIds) {
        Duration keepFor = properties.accessToken().ttl().plus(CLOCK_SKEW);
        for (String sessionId : sessionIds) {
            redis.opsForValue().set(KEY_PREFIX + sessionId, "ended", keepFor);
        }
    }

    /** Asked for every request that carries an access token: one quick Redis lookup. */
    public boolean contains(String sessionId) {
        return Boolean.TRUE.equals(redis.hasKey(KEY_PREFIX + sessionId));
    }
}
