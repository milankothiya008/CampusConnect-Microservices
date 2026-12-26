package com.campusconnect.userservice.registration.model;

import com.campusconnect.userservice.registration.dto.RegistrationAccepted;

public record RegistrationStarted(String registrationId, RegistrationAccepted response) {
}
