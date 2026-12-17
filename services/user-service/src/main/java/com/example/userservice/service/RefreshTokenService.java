
package com.example.userservice.service;

import com.example.userservice.dto.response.RotatedRefreshToken;
import com.example.userservice.entity.RefreshToken;
import com.example.userservice.entity.User;
import com.example.userservice.exception.InvalidRefreshTokenException;
import com.example.userservice.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final long refreshTokenExpiration;

    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            @Value("${jwt.refresh-token-expiration}")
            long refreshTokenExpiration
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

    @Transactional
    public String createRefreshToken(User user) {

        String rawToken = generateSecureToken();

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(hashToken(rawToken))
                .expiresAt(
                        LocalDateTime.now()
                                .plusNanos(refreshTokenExpiration * 1_000_000L)
                )
                .revokedAt(null)
                .replacedByTokenHash(null)
                .build();

        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    @Transactional
    public RotatedRefreshToken rotateRefreshToken(String rawToken) {

        String tokenHash = hashToken(rawToken);

        RefreshToken existingToken =
                refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                        .orElseThrow(() ->
                                new InvalidRefreshTokenException(
                                        "Invalid refresh token"
                                )
                        );

        if (existingToken.getRevokedAt() != null) {
            throw new InvalidRefreshTokenException(
                    "Refresh token has already been revoked"
            );
        }

        if (existingToken.getExpiresAt()
                .isBefore(LocalDateTime.now())) {

            throw new InvalidRefreshTokenException(
                    "Refresh token has expired"
            );
        }

        User user = existingToken.getUser();

        if (!user.isActive() || user.isDeleted()) {
            throw new InvalidRefreshTokenException(
                    "User account is disabled"
            );
        }

        String newRawToken = generateSecureToken();
        String newTokenHash = hashToken(newRawToken);

        // Revoke the old refresh token.
        existingToken.setRevokedAt(LocalDateTime.now());
        existingToken.setReplacedByTokenHash(newTokenHash);

        // Create replacement refresh token.
        RefreshToken replacement = RefreshToken.builder()
                .user(user)
                .tokenHash(newTokenHash)
                .expiresAt(
                        LocalDateTime.now()
                                .plusNanos(refreshTokenExpiration * 1_000_000L)
                )
                .revokedAt(null)
                .replacedByTokenHash(null)
                .build();

        refreshTokenRepository.save(existingToken);
        refreshTokenRepository.save(replacement);

        return new RotatedRefreshToken(
                user,
                newRawToken
        );
    }

    @Transactional
    public void revokeRefreshToken(String rawToken) {

        String tokenHash = hashToken(rawToken);

        refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                .ifPresent(token -> {

                    if (token.getRevokedAt() == null) {

                        token.setRevokedAt(LocalDateTime.now());

                        refreshTokenRepository.save(token);
                    }
                });
    }

    private String generateSecureToken() {

        byte[] randomBytes = new byte[32];

        secureRandom.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }

    private String hashToken(String rawToken) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    rawToken.getBytes(StandardCharsets.UTF_8)
            );

            return Base64.getEncoder()
                    .encodeToString(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 is not available",
                    exception
            );
        }
    }
}
