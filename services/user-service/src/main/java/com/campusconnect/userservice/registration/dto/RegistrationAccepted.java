package com.campusconnect.userservice.registration.dto;

/** Lets a client show "code expires in 10:00" and "resend in 60 s" countdowns. */
public record RegistrationAccepted(String email, long codeExpiresInSeconds, long resendAvailableInSeconds) {
}
