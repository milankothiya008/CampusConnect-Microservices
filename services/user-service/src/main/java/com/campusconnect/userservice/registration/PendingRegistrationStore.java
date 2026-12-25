package com.campusconnect.userservice.registration;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;


/**
 * Saves pending registrations in Redis as JSON, under {@code reg:pending:<id>}.
 *
 * <p>Redis deletes each entry when its time is up, so abandoned sign-ups need no cleanup job.
 * Each operation is a single Redis command (SET with expiry, GET, DEL), which is atomic on its own.
 */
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

    /** @return {@code null} if there is no such pending registration (never created, expired or finished) */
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
