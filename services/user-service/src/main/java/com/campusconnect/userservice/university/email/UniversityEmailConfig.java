package com.campusconnect.userservice.university.email;

import com.campusconnect.userservice.university.UniversityProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
class UniversityEmailConfig {

    /** Spring passes every {@link UniversityEmailRule} bean it finds, so a new rule class is picked up automatically. */
    @Bean
    UniversityEmailPolicy universityEmailPolicy(UniversityProperties properties, List<UniversityEmailRule> rules) {
        return new UniversityEmailPolicy(properties.emailDomain(), rules);
    }
}
