package com.campusconnect.userservice.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.mongodb.MongoDBContainer;

/**
 * Starts real MongoDB and Redis in Docker for the tests.
 *
 * <p>{@code @ServiceConnection} hands each container's host and port to Spring Boot, so no connection
 * settings are needed. Real servers, not in-memory fakes: unique indexes and Lua scripts behave exactly
 * as in production.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /** A replica set, like MongoDB Atlas: the login code uses transactions, which need one. */
    @Bean
    @ServiceConnection
    MongoDBContainer mongoContainer() {
        return new MongoDBContainer("mongo:8.0").withReplicaSet();
    }

    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redisContainer() {
        return new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);
    }
}
