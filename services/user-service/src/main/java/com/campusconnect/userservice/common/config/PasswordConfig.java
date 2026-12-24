package com.campusconnect.userservice.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Password hashing (F01 decision D15).
 *
 * <p>New hashes are stored with their algorithm as a prefix, e.g. {@code {bcrypt}$2a$10$...}. If we switch
 * algorithms one day, old hashes still verify, because each hash says how it was made.
 */
@Configuration
public class PasswordConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        DelegatingPasswordEncoder encoder =
                (DelegatingPasswordEncoder) PasswordEncoderFactories.createDelegatingPasswordEncoder();
        // Accounts created before F01 have plain BCrypt hashes without the "{bcrypt}" prefix.
        // Without this line those users could no longer sign in.
        encoder.setDefaultPasswordEncoderForMatches(new BCryptPasswordEncoder());
        return encoder;
    }
}
