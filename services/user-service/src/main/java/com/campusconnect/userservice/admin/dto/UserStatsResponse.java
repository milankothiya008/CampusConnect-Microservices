package com.campusconnect.userservice.admin.dto;

public record UserStatsResponse(
        long total,
        long students,
        long faculty,
        long deactivated,
        long joinedLast24Hours
) {
}
