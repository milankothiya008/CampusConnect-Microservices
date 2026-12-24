package com.campusconnect.userservice.university.email;

import java.util.Optional;

/**
 * One format of university email address (the Strategy pattern, F01 decision D3).
 *
 * <p>To support a new kind of address (say, PhD scholars), add a new {@code @Component} class that
 * implements this interface. No existing class has to change: the open/closed principle.
 */
public interface UniversityEmailRule {

    /**
     * @param localPart the part before {@code @}, already trimmed and lower case
     * @return who the address belongs to, or empty if this rule doesn't recognise the format
     */
    Optional<UniversityIdentity> match(String localPart);
}
