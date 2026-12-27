package com.campusconnect.userservice.password.controller;

import com.campusconnect.userservice.auth.controller.RefreshCookie;
import com.campusconnect.userservice.auth.dto.AuthResponse;
import com.campusconnect.userservice.auth.model.SignInResult;
import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.password.dto.ChangePasswordRequest;
import com.campusconnect.userservice.password.dto.CompleteResetRequest;
import com.campusconnect.userservice.password.dto.PasswordResetRequest;
import com.campusconnect.userservice.password.dto.ResetCodeSent;
import com.campusconnect.userservice.password.dto.ResetSession;
import com.campusconnect.userservice.password.dto.VerifyResetCodeRequest;
import com.campusconnect.userservice.password.service.PasswordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PasswordController {

    private final PasswordService passwordService;
    private final RefreshCookie refreshCookie;

    @PostMapping("/api/v1/auth/password-reset/request")
    public ResponseEntity<ApiResponse<ResetCodeSent>> requestReset(@Valid @RequestBody PasswordResetRequest request) {
        ResetCodeSent sent = passwordService.requestReset(request);
        return ResponseEntity.accepted()
                .body(ApiResponse.of("If this email has an account, a 6-digit code is on its way.", sent));
    }

    @PostMapping("/api/v1/auth/password-reset/verify")
    public ApiResponse<ResetSession> verifyCode(@Valid @RequestBody VerifyResetCodeRequest request) {
        return ApiResponse.of("Code accepted. Choose a new password.", passwordService.verifyCode(request));
    }

    @PostMapping("/api/v1/auth/password-reset/complete")
    public ApiResponse<Void> completeReset(@Valid @RequestBody CompleteResetRequest request) {
        passwordService.completeReset(request);
        return ApiResponse.of("Password changed. Sign in with your new password.", null);
    }

    @PostMapping("/api/v1/users/me/password")
    public ResponseEntity<ApiResponse<AuthResponse>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        SignInResult signedIn = passwordService.changePassword(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie.issue(signedIn.refreshToken()).toString())
                .body(ApiResponse.of("Password changed. Your other devices have been signed out.", signedIn.response()));
    }
}
