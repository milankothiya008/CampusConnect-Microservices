package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.auth.dto.AuthResponse;
import com.campusconnect.userservice.auth.dto.LoginRequest;
import com.campusconnect.userservice.auth.dto.LogoutRequest;
import com.campusconnect.userservice.auth.dto.RefreshTokenRequest;
import com.campusconnect.userservice.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sign-in and sessions. Registration endpoints live in {@code registration.RegistrationController}. */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.of("Signed in.", authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ApiResponse.of("Session renewed.", authService.refresh(request));
    }

    /** 204: it worked and there is nothing to say, so there is no body. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request);
    }
}
