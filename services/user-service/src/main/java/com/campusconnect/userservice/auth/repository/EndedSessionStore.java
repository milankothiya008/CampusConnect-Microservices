package com.campusconnect.userservice.auth.repository;

import com.campusconnect.userservice.auth.config.AuthProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Component
@RequiredArgsConstructor
public class EndedSessionStore {

    static final String KEY_PREFIX = "auth:ended-session:";

    private static final Duration CLOCK_SKEW = Duration.ofSeconds(60);

    private final StringRedisTemplate redis;
    private final AuthProperties properties;

    public void markEnded(List<String> sessionIds) {
        Duration keepFor = properties.accessToken().ttl().plus(CLOCK_SKEW);
        for (String sessionId : sessionIds) {
            redis.opsForValue().set(KEY_PREFIX + sessionId, "ended", keepFor);
        }
    }
}
