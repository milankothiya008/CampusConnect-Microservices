package com.campusconnect.userservice.user;

import com.campusconnect.userservice.user.dto.UpdateProfileRequest;
import com.campusconnect.userservice.user.dto.UserProfileResponse;
import com.campusconnect.userservice.user.dto.UserResponse;


import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser() {
         UserResponse response = userService.getUser();
         return ResponseEntity.ok(response);
    }

    @PatchMapping("/me/profile")
    public ResponseEntity<UserProfileResponse> updateMyProfile(
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        UserProfileResponse response =
                userService.updateMyProfile(request);

        return ResponseEntity.ok(response);
    }
}
