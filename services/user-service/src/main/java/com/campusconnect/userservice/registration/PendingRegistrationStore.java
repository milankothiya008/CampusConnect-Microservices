package com.campusconnect.userservice.registration;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
class PendingRegistrationStore {

    private static final String KEY_PREFIX = "reg:pending:";

    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;
    private final RegistrationProperties properties;

    void save(PendingRegistration pending) {
        redis.opsForValue().set(KEY_PREFIX + pending.id(), jsonMapper.writeValueAsString(pending),
                properties.pendingTtl());
    }

    PendingRegistration find(String id) {
        if (id == null) {
            return null;
        }
        String json = redis.opsForValue().get(KEY_PREFIX + id);
        if (json == null) {
            return null;
        }
        return jsonMapper.readValue(json, PendingRegistration.class);
    }

    void delete(String id) {
        redis.delete(KEY_PREFIX + id);
    }
}
