package com.example.userservice.service;

import com.example.userservice.dto.response.RotatedRefreshToken;
import com.example.userservice.entity.RefreshToken;
import com.example.userservice.entity.User;
import com.example.userservice.exception.InvalidRefreshTokenException;
import com.example.userservice.repository.RefreshTokenRepository;
import com.example.userservice.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

@Service
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final MongoTemplate mongoTemplate;

    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;

    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public String createRefreshToken(User user) {

        String rawToken = generateSecureToken();

        RefreshToken refreshToken = RefreshToken.builder()
                .userId(user.getId())
                .tokenHash(hashToken(rawToken))
                .expiresAt(getExpirationTime())
                .revoked(false)
                .revokedAt(null)
                .replacedByTokenHash(null)
                .build();

        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    @Transactional
    public RotatedRefreshToken rotateRefreshToken(String rawToken) {

        String tokenHash = hashToken(rawToken);
        LocalDateTime now = LocalDateTime.now();

        RefreshToken existingToken =
                refreshTokenRepository.findByTokenHash(tokenHash)
                        .orElseThrow(() ->
                                new InvalidRefreshTokenException(
                                        "Invalid refresh token"
                                )
                        );

        if (existingToken.isRevoked()
                || existingToken.getRevokedAt() != null) {

            throw new InvalidRefreshTokenException(
                    "Refresh token has already been revoked"
            );
        }

        if (!existingToken.getExpiresAt().isAfter(now)) {

            throw new InvalidRefreshTokenException(
                    "Refresh token has expired"
            );
        }

        User user = userRepository
                .findByIdAndDeletedFalse(existingToken.getUserId())
                .orElseThrow(() ->
                        new InvalidRefreshTokenException(
                                "User account not found"
                        )
                );

        if (!user.isActive()) {
            throw new InvalidRefreshTokenException(
                    "User account is disabled"
            );
        }

        String newRawToken = generateSecureToken();
        String newTokenHash = hashToken(newRawToken);

        /*
         * Atomic conditional update:
         * Only one concurrent request can revoke this token successfully.
         */
        Query query = new Query(
                Criteria.where("token_hash").is(tokenHash)
                        .and("revoked").is(false)
                        .and("revoked_at").is(null)
                        .and("expires_at").gt(now)
        );

        Update update = new Update()
                .set("revoked", true)
                .set("revoked_at", now)
                .set("replaced_by_token_hash", newTokenHash);

        RefreshToken revokedToken = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                RefreshToken.class
        );

        if (revokedToken == null) {
            throw new InvalidRefreshTokenException(
                    "Refresh token is invalid, expired or already used"
            );
        }

        RefreshToken replacement = RefreshToken.builder()
                .userId(user.getId())
                .tokenHash(newTokenHash)
                .expiresAt(getExpirationTime())
                .revoked(false)
                .revokedAt(null)
                .replacedByTokenHash(null)
                .build();

        refreshTokenRepository.save(replacement);

        return new RotatedRefreshToken(
                user,
                newRawToken
        );
    }

    @Transactional
    public void revokeRefreshToken(String rawToken) {

        String tokenHash = hashToken(rawToken);
        LocalDateTime now = LocalDateTime.now();

        Query query = new Query(
                Criteria.where("token_hash").is(tokenHash)
                        .and("revoked").is(false)
                        .and("revoked_at").is(null)
        );

        Update update = new Update()
                .set("revoked", true)
                .set("revoked_at", now);

        mongoTemplate.updateFirst(
                query,
                update,
                RefreshToken.class
        );
    }

    private LocalDateTime getExpirationTime() {
        return LocalDateTime.now().plusNanos(
                refreshTokenExpiration * 1_000_000L
        );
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
