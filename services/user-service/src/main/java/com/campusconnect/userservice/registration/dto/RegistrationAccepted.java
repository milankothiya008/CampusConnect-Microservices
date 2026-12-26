package com.campusconnect.userservice.registration.dto;

public record RegistrationAccepted(String email, long codeExpiresInSeconds, long resendAvailableInSeconds) {
}
