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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Sign-in, session renewal and sign-out (F02). This class only orchestrates: tokens are made in
 * {@link AccessTokenIssuer} and {@link RefreshTokenService}, guessing is limited in {@link LoginAttemptLimiter}.
 */
@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter loginAttempts;
    private final AccessTokenIssuer accessTokens;
    private final RefreshTokenService refreshTokens;
    private final UserMapper userMapper;

    /** Checked when the email has no account, so that case takes as long as a wrong password (see login). */
    private final String unknownAccountPasswordHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, LoginAttemptLimiter loginAttempts,
                       AccessTokenIssuer accessTokens, RefreshTokenService refreshTokens, UserMapper userMapper) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.loginAttempts = loginAttempts;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.userMapper = userMapper;
        this.unknownAccountPasswordHash = passwordEncoder.encode("there-is-no-such-account");
    }

    /** What the controller needs: the response body, and the refresh token for the cookie. */
    public record SignedIn(AuthResponse response, IssuedRefreshToken refreshToken) {
    }

    public SignedIn login(LoginRequest request) {
        loginAttempts.recordAttempt(request.email()); // throws once the limit is reached (D8)

        Optional<User> account = users.findByEmailAndDeletedFalse(request.email());
        // Check a password even when there is no such account: a fast "no" would reveal which emails exist.
        String storedHash = account.map(User::getPasswordHash).orElse(unknownAccountPasswordHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), storedHash);

        // Same answer for "no account", "wrong password" and "account disabled": nothing to learn from it.
        User user = account.filter(found -> passwordMatches && found.isActive())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));

        loginAttempts.reset(request.email());
        upgradePasswordHashIfOld(user, request.password());
        return signIn(user, refreshTokens.startSession(user.getId()));
    }

    /** @param refreshToken from the {@code cc_refresh} cookie; {@code null} if there was none */
    public SignedIn refresh(String refreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(refreshToken);

        // The account may have been disabled or deleted since the session started.
        Optional<User> user = users.findByIdAndDeletedFalse(rotation.userId()).filter(User::isActive);
        if (user.isEmpty()) {
            refreshTokens.endSession(rotation.nextToken().value());
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        return signIn(user.get(), rotation.nextToken());
    }

    public void logout(String refreshToken) {
        refreshTokens.endSession(refreshToken);
    }

    public void logoutEverywhere(String userId) {
        refreshTokens.endAllSessions(userId);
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
        AccessTokenIssuer.AccessToken accessToken = accessTokens.issue(user);
        AuthResponse body = new AuthResponse(accessToken.value(), "Bearer",
                accessToken.validFor().toSeconds(), userMapper.toResponse(user));
        return new SignedIn(body, refreshToken);
    }
}
