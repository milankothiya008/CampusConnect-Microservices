package com.campusconnect.userservice.auth.accesstoken;

import java.time.Duration;

public record AccessToken(String value, Duration validFor) {
}
