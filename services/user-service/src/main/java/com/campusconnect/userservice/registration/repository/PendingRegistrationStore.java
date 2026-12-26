package com.campusconnect.userservice.registration.repository;

import com.campusconnect.userservice.registration.config.RegistrationProperties;
import com.campusconnect.userservice.registration.model.PendingRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class PendingRegistrationStore {

    private static final String KEY_PREFIX = "reg:pending:";

    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;
    private final RegistrationProperties properties;

    public void save(PendingRegistration pending) {
        redis.opsForValue().set(KEY_PREFIX + pending.id(), jsonMapper.writeValueAsString(pending),
                properties.pendingTtl());
    }

    public PendingRegistration find(String id) {
        if (id == null) {
            return null;
        }
        String json = redis.opsForValue().get(KEY_PREFIX + id);
        if (json == null) {
            return null;
        }
        return jsonMapper.readValue(json, PendingRegistration.class);
    }

    public void delete(String id) {
        redis.delete(KEY_PREFIX + id);
    }
}
