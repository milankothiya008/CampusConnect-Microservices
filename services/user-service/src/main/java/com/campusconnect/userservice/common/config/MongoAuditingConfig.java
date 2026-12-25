package com.campusconnect.userservice.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.mongodb.config.EnableMongoAuditing;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Fills {@code created_at}, {@code updated_at}, {@code created_by} and {@code updated_by} of every
 * {@code BaseEntity} automatically when it is saved.
 */
@Configuration
@EnableMongoAuditing
public class MongoAuditingConfig {

    /** "By whom": the signed-in user's id (the token's {@code sub}); empty for anonymous requests and startup work. */
    @Bean
    AuditorAware<String> currentUserId() {
        return () -> {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !authentication.isAuthenticated()
                    || authentication instanceof AnonymousAuthenticationToken) {
                return Optional.empty();
            }
            return Optional.of(authentication.getName());
        };
    }
}
