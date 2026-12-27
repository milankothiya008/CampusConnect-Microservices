package com.campusconnect.userservice.password.dto;

public record ResetSession(String resetToken, long expiresInSeconds) {
}
