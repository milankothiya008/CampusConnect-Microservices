package com.campusconnect.userservice.admin.controller;

import com.campusconnect.userservice.admin.dto.UserStatsResponse;
import com.campusconnect.userservice.admin.service.UserStatsService;
import com.campusconnect.userservice.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/stats")
@RequiredArgsConstructor
public class UserStatsController {

    private final UserStatsService userStatsService;

    @GetMapping("/users")
    public ApiResponse<UserStatsResponse> getUserStats() {
        return ApiResponse.of("User statistics loaded.", userStatsService.getStats());
    }
}
