package com.campusconnect.userservice.registration.controller;

import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.registration.dto.RegisterRequest;
import com.campusconnect.userservice.registration.dto.RegistrationAccepted;
import com.campusconnect.userservice.registration.dto.ResendVerificationRequest;
import com.campusconnect.userservice.registration.dto.VerifyEmailRequest;
import com.campusconnect.userservice.registration.model.RegistrationStarted;
import com.campusconnect.userservice.registration.service.RegistrationService;
import com.campusconnect.userservice.user.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class RegistrationController {

    private static final String CHECK_YOUR_EMAIL = "Check your university email for a 6-digit verification code.";

    private final RegistrationService registrationService;
    private final RegistrationCookie registrationCookie;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<RegistrationAccepted>> register(@Valid @RequestBody RegisterRequest request) {
        RegistrationStarted started = registrationService.register(request);
        return ResponseEntity.accepted()
                .header(HttpHeaders.SET_COOKIE, registrationCookie.issue(started.registrationId()).toString())
                .body(ApiResponse.of(CHECK_YOUR_EMAIL, started.response()));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<ApiResponse<UserResponse>> verifyEmail(
            @CookieValue(name = RegistrationCookie.NAME, required = false) String cookie,
            @Valid @RequestBody VerifyEmailRequest request) {
        UserResponse user = registrationService.verify(RegistrationCookie.readId(cookie), request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, registrationCookie.clear().toString())
                .body(ApiResponse.of("Email verified. You can now sign in.", user));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<ApiResponse<RegistrationAccepted>> resendVerification(
            @CookieValue(name = RegistrationCookie.NAME, required = false) String cookie,
            @Valid @RequestBody ResendVerificationRequest request) {
        RegistrationAccepted accepted = registrationService.resend(RegistrationCookie.readId(cookie), request);
        return ResponseEntity.accepted().body(ApiResponse.of(CHECK_YOUR_EMAIL, accepted));
    }
}
