package com.campusconnect.userservice.university.service;

import com.campusconnect.userservice.university.model.UniversityIdentity;
import java.util.Optional;

public interface UniversityEmailRule {

    Optional<UniversityIdentity> match(String localPart);
}
