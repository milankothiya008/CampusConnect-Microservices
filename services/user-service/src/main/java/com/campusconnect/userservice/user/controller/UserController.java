package com.campusconnect.userservice.user.controller;

import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.user.dto.UpdateProfileRequest;
import com.campusconnect.userservice.user.dto.UserResponse;
import com.campusconnect.userservice.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public ApiResponse<UserResponse> getMyProfile() {
        return ApiResponse.of("Profile loaded.", userService.getMyProfile());
    }

    @PatchMapping
    public ApiResponse<UserResponse> updateMyProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.of("Profile updated.", userService.updateMyProfile(request));
    }
}
