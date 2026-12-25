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

/**
 * One refresh token of a login session (F02 D6).
 *
 * <p>A login starts a session. Every refresh replaces the session's token with a new one, so all tokens of
 * one login share a {@code sessionId}, and a detected theft can end the whole session at once.
 *
 * <p>Only the SHA-256 hash of the token is stored: a copy of this collection can't be used to sign in.
 * Times are {@link Instant}s (UTC), so every instance agrees on them, whatever its time zone.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for Spring Data when it reads from MongoDB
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

    /** TTL index: MongoDB deletes the document once this time has passed, so old tokens never pile up. */
    @Indexed(name = "expires_at_ttl", expireAfter = "0s")
    @Field("expires_at")
    private Instant expiresAt;

    /** The absolute end of the session: no refresh can extend it past this time. */
    @Field("session_expires_at")
    private Instant sessionExpiresAt;

    /** When this token was exchanged for the next one; {@code null} while it is the session's current token. */
    @Field("used_at")
    private Instant usedAt;

    /** When the session was ended, by logout or because a theft was detected. */
    @Field("revoked_at")
    private Instant revokedAt;

    /** The first token of a new session. */
    static RefreshToken startSession(String userId, String tokenHash, Instant now, Duration ttl, Duration maxLifetime) {
        RefreshToken token = new RefreshToken();
        token.userId = userId;
        token.sessionId = UUID.randomUUID().toString();
        token.sessionExpiresAt = now.plus(maxLifetime);
        token.setValue(tokenHash, now, ttl);
        return token;
    }

    /** The token that replaces this one, in the same session. */
    RefreshToken next(String tokenHash, Instant now, Duration ttl) {
        RefreshToken next = new RefreshToken();
        next.userId = userId;
        next.sessionId = sessionId;
        next.sessionExpiresAt = sessionExpiresAt;
        next.setValue(tokenHash, now, ttl);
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

    /** Valid for {@code ttl}, but never past the end of the session. */
    private void setValue(String tokenHash, Instant now, Duration ttl) {
        this.tokenHash = tokenHash;
        this.createdAt = now;
        Instant idleExpiry = now.plus(ttl);
        this.expiresAt = idleExpiry.isBefore(sessionExpiresAt) ? idleExpiry : sessionExpiresAt;
    }
}
