package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.registration.dto.RegistrationAccepted;

public record RegistrationStarted(String registrationId, RegistrationAccepted response) {
}
