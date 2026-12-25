package com.campusconnect.userservice.support;

import com.campusconnect.userservice.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Base class for tests that start the whole service against real MongoDB and Redis.
 *
 * <p>The {@code test} profile skips the config server (see application.yaml): tests must not depend on
 * another running service.
 * Every test starts from an empty Redis and empty users, refresh_tokens and audit_events collections,
 * so tests can't affect each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, RecordingMailer.Config.class, RecordingImageStorage.Config.class})
public abstract class IntegrationTest {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected RecordingMailer mailer;

    @Autowired
    protected RecordingImageStorage imageStorage;

    @Autowired
    protected StringRedisTemplate redis;

    @Autowired
    protected UserRepository users;

    @Autowired
    protected MongoTemplate mongo;

    @BeforeEach
    void startFromEmptyState() {
        redis.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushAll();
            return null;
        });
        users.deleteAll();
        mongo.remove(new Query(), "refresh_tokens");
        mongo.remove(new Query(), "audit_events");
        mailer.clear();
        imageStorage.clear();
    }
}
