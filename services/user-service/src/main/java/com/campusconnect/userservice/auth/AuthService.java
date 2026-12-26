package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.auth.accesstoken.AccessTokenIssuer;
import com.campusconnect.userservice.auth.dto.AuthResponse;
import com.campusconnect.userservice.auth.dto.LoginRequest;
import com.campusconnect.userservice.auth.refreshtoken.RefreshTokenService;
import com.campusconnect.userservice.auth.refreshtoken.RefreshTokenService.IssuedRefreshToken;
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


/**
 * Sign-in, session renewal and sign-out (F02). This class only orchestrates: tokens are made in
 * {@link AccessTokenIssuer} and {@link RefreshTokenService}, guessing is limited in {@link LoginAttemptLimiter}.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    /**
     * A real BCrypt hash of a text nobody uses. Checked when the email has no account, so that case
     * takes as long as a wrong password: a fast "no" would reveal which emails have an account.
     */
    private static final String NO_ACCOUNT_HASH = "{bcrypt}" + new BCryptPasswordEncoder().encode("no-such-account");

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter loginAttempts;
    private final AccessTokenIssuer accessTokens;
    private final RefreshTokenService refreshTokens;
    private final UserMapper userMapper;
    private final UniversityEmailPolicy emailPolicy;
    private final UniversityProperties university;

    /** What the controller needs: the response body, and the refresh token for the cookie. */
    public record SignedIn(AuthResponse response, IssuedRefreshToken refreshToken) {
    }

    public SignedIn login(LoginRequest request) {
        // Not a student, faculty or admin address: no account can exist, so don't even look (SRS R1.4).
        if (!isUniversityAddress(request.email())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        loginAttempts.recordAttempt(request.email()); // throws once the limit is reached (D8)

        User user = users.findByEmailAndDeletedFalse(request.email()).orElse(null);
        String storedHash = (user == null) ? NO_ACCOUNT_HASH : user.getPasswordHash();
        boolean passwordMatches = passwordEncoder.matches(request.password(), storedHash);

        // Same answer for "no account" and "wrong password": a guesser learns nothing.
        if (user == null || !passwordMatches) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        // Only someone who knows the password learns that the account is deactivated: its owner (F04 D3).
        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }

        loginAttempts.reset(request.email());
        upgradePasswordHashIfOld(user, request.password());
        return startNewSession(user);
    }

    /** @param refreshToken from the {@code cc_refresh} cookie; {@code null} if there was none */
    public SignedIn refresh(String refreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(refreshToken);

        // The account may have been disabled or deleted since the session started.
        User user = users.findByIdAndDeletedFalse(rotation.userId()).orElse(null);
        if (user == null || !user.isActive()) {
            refreshTokens.endSession(rotation.nextToken().value());
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        return signIn(user, rotation.nextToken());
    }

    /** A new session (refresh token + access token) for a user who has just proved who they are. */
    public SignedIn startNewSession(User user) {
        return signIn(user, refreshTokens.startSession(user.getId()));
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

    /**
     * Hashes made before F01 have no {@code {bcrypt}} prefix (F01 D15). Sign-in is the only moment we have
     * the plain password, so that is when such a hash is replaced by one in today's format.
     */
    private void upgradePasswordHashIfOld(User user, String password) {
        if (passwordEncoder.upgradeEncoding(user.getPasswordHash())) {
            users.replacePasswordHash(user.getId(), user.getPasswordHash(), passwordEncoder.encode(password));
        }
    }

    private SignedIn signIn(User user, IssuedRefreshToken refreshToken) {
        AccessTokenIssuer.AccessToken accessToken = accessTokens.issue(user, refreshToken.sessionId());
        AuthResponse body = new AuthResponse(accessToken.value(), "Bearer",
                accessToken.validFor().toSeconds(), userMapper.toResponse(user));
        return new SignedIn(body, refreshToken);
    }
}
