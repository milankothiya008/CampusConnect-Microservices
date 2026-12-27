package com.campusconnect.userservice.admin.service;

import com.campusconnect.userservice.admin.dto.UserStatsResponse;
import com.campusconnect.userservice.user.model.Role;
import com.campusconnect.userservice.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserStatsService {

    private static final List<Role> PEOPLE_ROLES = List.of(Role.STUDENT, Role.FACULTY);
    private static final Duration RECENT = Duration.ofHours(24);

    private final UserRepository users;

    public UserStatsResponse getStats() {
        long students = users.countByDeletedFalseAndRole(Role.STUDENT);
        long faculty = users.countByDeletedFalseAndRole(Role.FACULTY);
        long deactivated = users.countByDeletedFalseAndRoleInAndActiveFalse(PEOPLE_ROLES);
        Instant since = Instant.now().minus(RECENT);
        long joinedLast24Hours = users.countByDeletedFalseAndRoleInAndCreatedAtAfter(PEOPLE_ROLES, since);
        return new UserStatsResponse(students + faculty, students, faculty, deactivated, joinedLast24Hours);
    }
}
