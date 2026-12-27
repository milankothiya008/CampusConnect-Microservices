package com.campusconnect.userservice.media.controller;

import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.media.dto.AvatarUploadTicket;
import com.campusconnect.userservice.media.dto.ConfirmAvatarRequest;
import com.campusconnect.userservice.media.service.AvatarService;
import com.campusconnect.userservice.user.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me/avatar")
@RequiredArgsConstructor
public class AvatarController {

    private final AvatarService avatarService;

    @PostMapping("/upload-ticket")
    public ApiResponse<AvatarUploadTicket> createUploadTicket() {
        return ApiResponse.of("Upload the photo to uploadUrl with these fields.", avatarService.createUploadTicket());
    }

    @PutMapping
    public ApiResponse<UserResponse> confirmUpload(@Valid @RequestBody ConfirmAvatarRequest request) {
        return ApiResponse.of("Profile photo updated.", avatarService.confirmUpload(request));
    }

    @DeleteMapping
    public ApiResponse<UserResponse> removeAvatar() {
        return ApiResponse.of("Profile photo removed.", avatarService.removeAvatar());
    }
}
