package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.auth.dto.AuthResponse;
import com.campusconnect.userservice.auth.dto.LoginRequest;
import com.campusconnect.userservice.auth.dto.LogoutRequest;
import com.campusconnect.userservice.auth.dto.RefreshTokenRequest;
import com.campusconnect.userservice.auth.dto.RotatedRefreshToken;
import com.campusconnect.userservice.common.error.EmailAlreadyExistsException;
import com.campusconnect.userservice.registration.RegistrationProperties;
import com.campusconnect.userservice.registration.dto.RegisterRequest;
import com.campusconnect.userservice.registration.dto.RegistrationResponse;
import com.campusconnect.userservice.registration.dto.ResendOtpRequest;
import com.campusconnect.userservice.registration.dto.VerifyEmailRequest;
import com.campusconnect.userservice.user.AccountType;
import com.campusconnect.userservice.user.GlobalRole;
import com.campusconnect.userservice.user.User;
import com.campusconnect.userservice.user.UserMapper;
import com.campusconnect.userservice.user.UserRepository;
import com.campusconnect.userservice.verification.OtpService;


import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

private final UserRepository userRepository;
private final PasswordEncoder passwordEncoder;
private final AuthenticationManager authenticationManager;
private final JwtService jwtService;
private final RefreshTokenService refreshTokenService;
private final UserMapper userMapper;
private final JwtProperties jwtProperties;
private final RegistrationProperties registrationProperties;
private final OtpService otpService;

@Transactional

public RegistrationResponse register(RegisterRequest request) {

    String email = normalizeEmail(request.email());

    validateRegistrationEmail(email, request.accountType());

    if (userRepository.existsByEmailAndDeletedFalse(email)) {
        throw new EmailAlreadyExistsException(
                "Email is already registered"
        );
    }

    User user = userMapper.toEntity(request);

    user.setName(request.name().trim());
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode(request.password()));

    user.setGlobalRole(GlobalRole.USER);
    user.setEmailVerified(false);
    user.setActive(true);
    user.setDeleted(false);

    try {
        userRepository.save(user);

    } catch (DuplicateKeyException ex) {
        throw new EmailAlreadyExistsException(
                "Email is already registered"
        );
    }

    otpService.generateAndSendOtp(email);

    return new RegistrationResponse(
            email,
            "Registration successful. Please verify your email using the OTP sent."
    );
}

public AuthResponse login(LoginRequest request) {

    String email = normalizeEmail(request.email());

    Authentication authentication =
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            email,
                            request.password()
                    )
            );

    User user = userRepository.findByEmailAndDeletedFalse(email)
            .orElseThrow(() ->
                    new IllegalArgumentException(
                            "Invalid email or password"
                    )
            );

    String accessToken = jwtService.generateAccessToken(user);

    String refreshToken =
            refreshTokenService.createRefreshToken(user);

    return buildAuthResponse(
            accessToken,
            refreshToken,
            user
    );
}

public AuthResponse refresh(RefreshTokenRequest request) {

    RotatedRefreshToken rotatedToken =
            refreshTokenService.rotateRefreshToken(
                    request.refreshToken()
            );

    User user = rotatedToken.user();

    String accessToken = jwtService.generateAccessToken(user);

    return buildAuthResponse(
            accessToken,
            rotatedToken.rawRefreshToken(),
            user
    );
}

public void logout(LogoutRequest request) {

    refreshTokenService.revokeRefreshToken(
            request.refreshToken()
    );
}

private AuthResponse buildAuthResponse(
        String accessToken,
        String refreshToken,
        User user
) {
    return new AuthResponse(
            accessToken,
            refreshToken,
            "Bearer",
            getAccessTokenExpiration(),
            userMapper.toResponse(user)
    );
}

private String normalizeEmail(String email) {
    return email.trim().toLowerCase();
}

public long getAccessTokenExpiration() {
    return jwtProperties.accessTokenExpiration();
}

    private void validateRegistrationEmail(
            String email,
            AccountType accountType
    ) {

        RegistrationProperties.EmailRule rule =
                registrationProperties.getEmailRules().get(accountType);

        if (rule == null) {
            throw new IllegalArgumentException(
                    "Registration is not allowed for this account type"
            );
        }

        if (rule.getPattern() != null &&
                !email.matches(rule.getPattern())) {

            throw new IllegalArgumentException(
                    "Email does not match the required format"
            );
        }

        if (rule.getAllowedEmails() != null &&
                rule.getAllowedEmails().length > 0 &&
                Arrays.stream(rule.getAllowedEmails())
                        .noneMatch(allowed ->
                                allowed.equalsIgnoreCase(email))) {

            throw new IllegalArgumentException(
                    "This email is not authorized to register"
            );
        }
    }


    public void verifyEmail(VerifyEmailRequest request) {

        String email = normalizeEmail(request.email());

        User user = userRepository.findByEmailAndDeletedFalse(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid email or OTP"
                ));

        if (user.isEmailVerified()) {
            throw new IllegalStateException(
                    "Email is already verified"
            );
        }

        boolean valid = otpService.verifyOtp(email, request.otp());

        if (!valid) {
            throw new IllegalArgumentException(
                    "Invalid or expired OTP"
            );
        }

        user.setEmailVerified(true);
        userRepository.save(user);
    }

    public void resendOtp(ResendOtpRequest request) {

        String email = normalizeEmail(request.email());

        User user = userRepository.findByEmailAndDeletedFalse(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unable to process OTP request"
                ));

        if (user.isEmailVerified()) {
            throw new IllegalStateException(
                    "Email is already verified"
            );
        }

        otpService.generateAndSendOtp(email);
    }


    

}
