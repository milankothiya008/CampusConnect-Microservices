package com.campusconnect.userservice.university.config;

import com.campusconnect.userservice.university.service.UniversityEmailPolicy;
import com.campusconnect.userservice.university.service.UniversityEmailRule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class UniversityEmailConfig {

    @Bean
    UniversityEmailPolicy universityEmailPolicy(UniversityProperties properties, List<UniversityEmailRule> rules) {
        return new UniversityEmailPolicy(properties.emailDomain(), rules);
    }
}
