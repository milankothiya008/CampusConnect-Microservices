package com.campusconnect.userservice.common.ratelimit;

public record RateLimitResult(boolean allowed, long retryAfterSeconds) {
}
