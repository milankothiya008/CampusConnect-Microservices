package com.campusconnect.userservice.auth.refreshtoken;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Document("refresh_tokens")
public class RefreshToken {

    @Id
    private String id;

    @Indexed(unique = true)
    @Field("token_hash")
    private String tokenHash;

    @Indexed
    @Field("user_id")
    private String userId;

    @Indexed
    @Field("session_id")
    private String sessionId;

    @Field("created_at")
    private Instant createdAt;

    @Indexed(name = "expires_at_ttl", expireAfter = "0s")
    @Field("expires_at")
    private Instant expiresAt;

    @Field("session_expires_at")
    private Instant sessionExpiresAt;

    @Field("used_at")
    private Instant usedAt;

    @Field("revoked_at")
    private Instant revokedAt;

    static RefreshToken startSession(String userId, String tokenHash, Instant now, Duration ttl, Duration maxLifetime) {
        RefreshToken token = new RefreshToken();
        token.userId = userId;
        token.sessionId = UUID.randomUUID().toString();
        token.sessionExpiresAt = now.plus(maxLifetime);
        token.setHashAndExpiry(tokenHash, now, ttl);
        return token;
    }

    RefreshToken nextInSession(String tokenHash, Instant now, Duration ttl) {
        RefreshToken next = new RefreshToken();
        next.userId = userId;
        next.sessionId = sessionId;
        next.sessionExpiresAt = sessionExpiresAt;
        next.setHashAndExpiry(tokenHash, now, ttl);
        return next;
    }

    boolean isUsed() {
        return usedAt != null;
    }

    boolean isRevoked() {
        return revokedAt != null;
    }

    boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    private void setHashAndExpiry(String tokenHash, Instant now, Duration ttl) {
        this.tokenHash = tokenHash;
        this.createdAt = now;
        Instant idleExpiry = now.plus(ttl);
        this.expiresAt = idleExpiry.isBefore(sessionExpiresAt) ? idleExpiry : sessionExpiresAt;
    }
}
