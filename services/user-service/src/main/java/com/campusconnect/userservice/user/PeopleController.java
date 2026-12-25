package com.campusconnect.userservice.user;

import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.common.api.PageResponse;
import com.campusconnect.userservice.user.dto.PublicProfileResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Other people, for any signed-in user. {@code /api/v1/users/me} is {@link UserController}: Spring prefers
 * the exact path "me" over the {@code {userId}} pattern.
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class PeopleController {

    private final PeopleService peopleService;

    /** {@code ?name=pat} finds "Asha Patel" and "Priya Patil". */
    @GetMapping
    public ApiResponse<PageResponse<PublicProfileResponse>> search(
            @RequestParam(required = false) String name,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.of("People found.", peopleService.searchByName(name, page, size));
    }

    @GetMapping("/{userId}")
    public ApiResponse<PublicProfileResponse> getProfile(@PathVariable String userId) {
        return ApiResponse.of("Profile loaded.", peopleService.getProfile(userId));
    }
}
