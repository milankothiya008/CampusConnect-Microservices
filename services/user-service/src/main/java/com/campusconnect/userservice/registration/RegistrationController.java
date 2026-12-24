package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.registration.dto.RegisterRequest;
import com.campusconnect.userservice.registration.dto.RegisteredUser;
import com.campusconnect.userservice.registration.dto.RegistrationAccepted;
import com.campusconnect.userservice.registration.dto.ResendVerificationRequest;
import com.campusconnect.userservice.registration.dto.VerifyEmailRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only: validate the body, read or set the cookie, call the service. No business rules here.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class RegistrationController {

    /** Same text whether or not the email already has an account (F01 decision D7). */
    private static final String CHECK_YOUR_EMAIL = "Check your university email for a 6-digit verification code.";

    private final RegistrationService registrationService;
    private final RegistrationCookie registrationCookie;

    /** 202 Accepted, not 201 Created: the account doesn't exist until the email is verified. */
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<RegistrationAccepted>> register(@Valid @RequestBody RegisterRequest request) {
        RegistrationService.Started started = registrationService.register(request);
        return ResponseEntity.accepted()
                .header(HttpHeaders.SET_COOKIE, registrationCookie.issue(started.registrationId()).toString())
                .body(ApiResponse.of(CHECK_YOUR_EMAIL, started.response()));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<ApiResponse<RegisteredUser>> verifyEmail(
            @CookieValue(name = RegistrationCookie.NAME, required = false) String cookie,
            @Valid @RequestBody VerifyEmailRequest request) {
        RegisteredUser user = registrationService.verify(RegistrationCookie.readId(cookie), request);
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
