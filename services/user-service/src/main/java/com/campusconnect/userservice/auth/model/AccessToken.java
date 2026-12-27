package com.campusconnect.userservice.auth.model;

import java.time.Duration;

public record AccessToken(String value, Duration validFor) {
}
