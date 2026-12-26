package com.campusconnect.userservice.auth.refreshtoken;

import com.campusconnect.userservice.auth.AuthProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * The list of ended sessions, in Redis (F02 D10). user-service only <b>writes</b> it; the API gateway
 * <b>reads</b> it and refuses every access token whose {@code sid} is listed (F07).
 *
 * <p>A session ends at sign-out, sign-out everywhere, a password change or reset, a deactivated account,
 * or a stolen refresh token.
 *
 * <p>Key {@code auth:ended-session:<sessionId>}, value {@code ended}. It only has to live as long as the
 * session's last access token could; after that the token has expired anyway, and Redis deletes the key
 * by itself. So the list stays tiny, whatever the number of users.
 */
@Component
@RequiredArgsConstructor
class EndedSessions {

    /** The gateway reads exactly this prefix: change both together. */
    static final String KEY_PREFIX = "auth:ended-session:";

    /** A token is accepted up to 60 seconds after its {@code exp} (clock tolerance): keep the key that much longer. */
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(60);

    private final StringRedisTemplate redis;
    private final AuthProperties properties;

    void addAll(List<String> sessionIds) {
        Duration keepFor = properties.accessToken().ttl().plus(CLOCK_SKEW);
        for (String sessionId : sessionIds) {
            redis.opsForValue().set(KEY_PREFIX + sessionId, "ended", keepFor);
        }
    }
}
