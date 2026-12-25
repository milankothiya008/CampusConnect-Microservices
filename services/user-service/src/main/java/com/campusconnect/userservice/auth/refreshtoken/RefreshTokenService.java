package com.campusconnect.userservice.auth.refreshtoken;

import com.campusconnect.userservice.auth.AuthProperties;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.text.Hashing;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

/**
 * Login sessions, kept alive by refresh tokens (F02 D6, D7).
 *
 * <p>Each refresh swaps the session's token for a new one ("rotation"), so a token works only once.
 * If a used token comes back later, someone has a copy of it: the whole session ends ("reuse detection").
 *
 * <p>No MongoDB transaction: every step is one single-document operation, ordered so that a crash at any
 * point leaves the user either still signed in or cleanly signed out.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32; // 256 random bits: impossible to guess

    private final RefreshTokenRepository tokens;
    private final MongoTemplate mongo;
    private final AuthProperties properties;
    private final SecureRandom random = new SecureRandom();

    /** A refresh token as the client receives it, exactly once. We keep only its hash. */
    public record IssuedRefreshToken(String value, Instant expiresAt) {
    }

    /** The result of a refresh: whose session it is, and the token that replaces the old one. */
    public record Rotation(String userId, IssuedRefreshToken nextToken) {
    }

    public IssuedRefreshToken startSession(String userId) {
        String value = newTokenValue();
        AuthProperties.RefreshTokenSettings settings = properties.refreshToken();
        RefreshToken token = tokens.insert(RefreshToken.startSession(
                userId, Hashing.sha256Hex(value), Instant.now(), settings.ttl(), settings.sessionMaxLifetime()));
        return new IssuedRefreshToken(value, token.getExpiresAt());
    }

    /** @throws BusinessException {@code INVALID_REFRESH_TOKEN} if the token can't be used (any reason) */
    public Rotation rotate(String tokenValue) {
        Instant now = Instant.now();
        RefreshToken current = findCurrentToken(tokenValue, now);

        // 1. Save the next token first. If we crash right after this line, the old token still works.
        String nextValue = newTokenValue();
        RefreshToken next = tokens.insert(current.next(Hashing.sha256Hex(nextValue), now, properties.refreshToken().ttl()));

        // 2. Mark the current token used, unless another request already did: one atomic update.
        if (!markUsed(current, now)) {
            tokens.delete(next); // this request lost the race: undo step 1
            RefreshToken latest = tokens.findById(current.getId()).orElse(null);
            if (latest != null && latest.isUsed()) {
                reactToReuse(latest, now);
            }
            throw sessionEnded();
        }
        return new Rotation(current.getUserId(), new IssuedRefreshToken(nextValue, next.getExpiresAt()));
    }

    /** Logout: ends the session this token belongs to. Unknown or already-ended tokens are ignored. */
    public void endSession(String tokenValue) {
        RefreshToken token = findByValue(tokenValue);
        if (token != null) {
            revokeSession(token.getSessionId(), Instant.now());
        }
    }

    /** "Sign out everywhere": ends every session of the user. */
    public void endAllSessions(String userId) {
        revokeActive(Criteria.where("user_id").is(userId), Instant.now());
    }

    private RefreshToken findCurrentToken(String tokenValue, Instant now) {
        RefreshToken token = findByValue(tokenValue);
        if (token == null || token.isRevoked() || token.isExpired(now)) {
            throw sessionEnded();
        }
        if (token.isUsed()) {
            reactToReuse(token, now);
            throw sessionEnded();
        }
        return token;
    }

    /**
     * A used token came back. Seconds after its use, it is a second tab refreshing at the same moment:
     * refuse only this request. Later than that, it can only be a copy: end the whole session (D7).
     */
    private void reactToReuse(RefreshToken token, Instant now) {
        boolean secondTab = token.getUsedAt().plus(properties.refreshToken().reuseGracePeriod()).isAfter(now);
        if (!secondTab) {
            log.warn("A used refresh token was presented again; ending session {}", token.getSessionId());
            revokeSession(token.getSessionId(), now);
        }
    }

    /** Sets {@code used_at} only if nobody else has: of two parallel refreshes, exactly one wins. */
    private boolean markUsed(RefreshToken token, Instant now) {
        Query stillCurrent = Query.query(Criteria.where("_id").is(token.getId())
                .and("used_at").is(null)
                .and("revoked_at").is(null));
        return mongo.updateFirst(stillCurrent, new Update().set("used_at", now), RefreshToken.class)
                .getModifiedCount() == 1;
    }

    private void revokeSession(String sessionId, Instant now) {
        revokeActive(Criteria.where("session_id").is(sessionId), now);
    }

    private void revokeActive(Criteria which, Instant now) {
        Query active = Query.query(which.and("revoked_at").is(null));
        mongo.updateMulti(active, new Update().set("revoked_at", now), RefreshToken.class);
    }

    /** @return {@code null} if there is no such token */
    private RefreshToken findByValue(String tokenValue) {
        if (tokenValue == null || tokenValue.isBlank()) {
            return null;
        }
        return tokens.findByTokenHash(Hashing.sha256Hex(tokenValue)).orElse(null);
    }

    private String newTokenValue() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** One answer for every failure: the client only needs to know "sign in again". */
    private BusinessException sessionEnded() {
        return new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
    }
}
