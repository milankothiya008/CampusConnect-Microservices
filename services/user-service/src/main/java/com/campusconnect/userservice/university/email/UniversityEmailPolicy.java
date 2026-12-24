package com.campusconnect.userservice.university.email;

import com.campusconnect.userservice.common.text.Emails;

import java.util.List;
import java.util.Optional;

/**
 * Decides whether an email address belongs to the university, and to whom.
 *
 * <p>Plain Java with no Spring annotations, so unit tests can create it with {@code new} and run in
 * milliseconds. Spring creates the real one in {@link UniversityEmailConfig}.
 */
public class UniversityEmailPolicy {

    private final String domainSuffix;
    private final List<UniversityEmailRule> rules;

    public UniversityEmailPolicy(String emailDomain, List<UniversityEmailRule> rules) {
        this.domainSuffix = "@" + Emails.normalize(emailDomain);
        this.rules = List.copyOf(rules);
    }

    /** Empty when the address is not a university address, or matches no known format. */
    public Optional<UniversityIdentity> identify(String email) {
        String normalized = Emails.normalize(email);
        if (normalized == null || !normalized.endsWith(domainSuffix)) {
            return Optional.empty();
        }
        String localPart = normalized.substring(0, normalized.length() - domainSuffix.length());
        // The formats can never match the same address, so the order of the rules doesn't matter.
        return rules.stream()
                .map(rule -> rule.match(localPart))
                .flatMap(Optional::stream)
                .findFirst();
    }

    public String emailDomain() {
        return domainSuffix.substring(1);
    }
}
