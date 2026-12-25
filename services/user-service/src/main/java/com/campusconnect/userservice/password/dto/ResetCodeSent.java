package com.campusconnect.userservice.password.dto;

/** Lets a client show "code expires in 10:00" and "resend in 60 s" countdowns. */
public record ResetCodeSent(String email, long codeExpiresInSeconds, long resendAvailableInSeconds) {
}
