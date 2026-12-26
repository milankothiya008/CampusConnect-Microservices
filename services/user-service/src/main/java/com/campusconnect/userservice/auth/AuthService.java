package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.auth.accesstoken.AccessToken;
import com.campusconnect.userservice.auth.accesstoken.AccessTokenIssuer;
import com.campusconnect.userservice.auth.dto.AuthResponse;
import com.campusconnect.userservice.auth.dto.LoginRequest;
import com.campusconnect.userservice.auth.refreshtoken.RefreshTokenService;
import com.campusconnect.userservice.auth.refreshtoken.IssuedRefreshToken;
import com.campusconnect.userservice.auth.refreshtoken.RefreshTokenRotation;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.user.User;
import com.campusconnect.userservice.user.UserMapper;
import com.campusconnect.userservice.user.UserRepository;
import com.campusconnect.userservice.common.text.Emails;
import com.campusconnect.userservice.university.UniversityProperties;
import com.campusconnect.userservice.university.email.UniversityEmailPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String NO_ACCOUNT_HASH = "{bcrypt}" + new BCryptPasswordEncoder().encode("no-such-account");

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter loginAttempts;
    private final AccessTokenIssuer accessTokens;
    private final RefreshTokenService refreshTokens;
    private final UserMapper userMapper;
    private final UniversityEmailPolicy emailPolicy;
    private final UniversityProperties university;

    public SignInResult login(LoginRequest request) {
        if (!isUniversityAddress(request.email())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        loginAttempts.recordAttempt(request.email());

        User user = users.findByEmailAndDeletedFalse(request.email()).orElse(null);
        String storedHash = (user == null) ? NO_ACCOUNT_HASH : user.getPasswordHash();
        boolean passwordMatches = passwordEncoder.matches(request.password(), storedHash);

        if (user == null || !passwordMatches) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }

        loginAttempts.clearAttempts(request.email());
        upgradePasswordHashIfOld(user, request.password());
        return startNewSession(user);
    }

    public SignInResult refresh(String refreshToken) {
        RefreshTokenRotation rotation = refreshTokens.rotate(refreshToken);

        User user = users.findByIdAndDeletedFalse(rotation.userId()).orElse(null);
        if (user == null || !user.isActive()) {
            refreshTokens.endSession(rotation.nextToken().value());
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        return buildSignInResult(user, rotation.nextToken());
    }

    public SignInResult startNewSession(User user) {
        return buildSignInResult(user, refreshTokens.startSession(user.getId()));
    }

    public void logout(String refreshToken) {
        refreshTokens.endSession(refreshToken);
    }

    public void logoutEverywhere(String userId) {
        refreshTokens.endAllSessions(userId);
    }

    private boolean isUniversityAddress(String email) {
        return emailPolicy.identify(email).isPresent() || email.equals(Emails.normalize(university.adminEmail()));
    }

    private void upgradePasswordHashIfOld(User user, String password) {
        if (passwordEncoder.upgradeEncoding(user.getPasswordHash())) {
            users.upgradePasswordHash(user.getId(), user.getPasswordHash(), passwordEncoder.encode(password));
        }
    }

    private SignInResult buildSignInResult(User user, IssuedRefreshToken refreshToken) {
        AccessToken accessToken = accessTokens.issue(user, refreshToken.sessionId());
        AuthResponse body = new AuthResponse(accessToken.value(), "Bearer",
                accessToken.validFor().toSeconds(), userMapper.toResponse(user));
        return new SignInResult(body, refreshToken);
    }
}
