package com.campusconnect.userservice.password.dto;

public record ResetCodeSent(String email, long codeExpiresInSeconds, long resendAvailableInSeconds) {
}
