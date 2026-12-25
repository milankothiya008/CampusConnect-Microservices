package com.campusconnect.userservice.user.dto;

import com.campusconnect.userservice.user.Role;

/**
 * What anyone signed in may see about another person (SRS R1.8, S9 privacy).
 * Never the email, the phone or the settings. Clubs and achievements are owned by other services.
 */
public record PublicProfileResponse(
        String id,
        String name,
        Role role,
        String departmentCode,
        String batchCode,
        String avatarUrl
) {
}
