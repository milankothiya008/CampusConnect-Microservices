package com.campusconnect.userservice.auth.controller;

import com.campusconnect.userservice.auth.dto.AuthResponse;
import com.campusconnect.userservice.auth.dto.LoginRequest;
import com.campusconnect.userservice.auth.model.SignInResult;
import com.campusconnect.userservice.auth.service.AuthService;
import com.campusconnect.userservice.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RefreshCookie refreshCookie;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        return respondWithSession("Signed in.", authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken) {
        return respondWithSession("Session renewed.", authService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = RefreshCookie.NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return respondSignedOut();
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutEverywhere(@AuthenticationPrincipal Jwt accessToken) {
        authService.logoutEverywhere(accessToken.getSubject());
        return respondSignedOut();
    }

    private ResponseEntity<ApiResponse<AuthResponse>> respondWithSession(String message, SignInResult signedIn) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie.issue(signedIn.refreshToken()).toString())
                .body(ApiResponse.of(message, signedIn.response()));
    }

    private ResponseEntity<Void> respondSignedOut() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie.clear().toString())
                .build();
    }
}
