package com.campusconnect.userservice.user.controller;

import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.common.api.PageResponse;
import com.campusconnect.userservice.user.dto.PublicProfileResponse;
import com.campusconnect.userservice.user.model.Role;
import com.campusconnect.userservice.user.service.PeopleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class PeopleController {

    private final PeopleService peopleService;

    @GetMapping
    public ApiResponse<PageResponse<PublicProfileResponse>> search(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) Role role,
            @RequestParam(name = "department", required = false) List<String> departmentCodes,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.of("People found.", peopleService.search(name, email, role, departmentCodes, page, size));
    }

    @GetMapping("/{userId}")
    public ApiResponse<PublicProfileResponse> getProfile(@PathVariable String userId) {
        return ApiResponse.of("Profile loaded.", peopleService.getProfile(userId));
    }
}
