package com.campusconnect.userservice.university.email;

import java.util.Optional;

public interface UniversityEmailRule {

    Optional<UniversityIdentity> match(String localPart);
}
