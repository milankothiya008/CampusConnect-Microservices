package com.campusconnect.userservice.university.service;

import com.campusconnect.userservice.common.util.Emails;
import com.campusconnect.userservice.university.model.UniversityIdentity;

import java.util.List;
import java.util.Optional;

public class UniversityEmailPolicy {

    private final String domainSuffix;
    private final List<UniversityEmailRule> rules;

    public UniversityEmailPolicy(String emailDomain, List<UniversityEmailRule> rules) {
        this.domainSuffix = "@" + Emails.normalize(emailDomain);
        this.rules = List.copyOf(rules);
    }

    public Optional<UniversityIdentity> identify(String email) {
        String normalized = Emails.normalize(email);
        if (normalized == null || !normalized.endsWith(domainSuffix)) {
            return Optional.empty();
        }
        String localPart = normalized.substring(0, normalized.length() - domainSuffix.length());
        for (UniversityEmailRule rule : rules) {
            Optional<UniversityIdentity> identity = rule.match(localPart);
            if (identity.isPresent()) {
                return identity;
            }
        }
        return Optional.empty();
    }

    public String emailDomain() {
        return domainSuffix.substring(1);
    }
}
