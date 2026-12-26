package com.campusconnect.userservice.auth.refreshtoken;

import com.campusconnect.userservice.auth.AuthProperties;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.text.Hashing;
import com.campusconnect.userservice.common.text.SecureTokens;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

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

    private final RefreshTokenRepository tokens;
    private final MongoTemplate mongo;
    private final AuthProperties properties;
    private final EndedSessions endedSessions;

    /**
     * A refresh token as the client receives it, exactly once. We keep only its hash.
     *
     * @param sessionId the login this token belongs to; the access token carries it too (F02 D10)
     */
    public record IssuedRefreshToken(String value, String sessionId, Instant expiresAt) {
    }

    /** The result of a refresh: whose session it is, and the token that replaces the old one. */
    public record Rotation(String userId, IssuedRefreshToken nextToken) {
    }

    public IssuedRefreshToken startSession(String userId) {
        String value = SecureTokens.generate();
        AuthProperties.RefreshTokenSettings settings = properties.refreshToken();
        RefreshToken token = tokens.insert(RefreshToken.startSession(
                userId, Hashing.sha256Hex(value), Instant.now(), settings.ttl(), settings.sessionMaxLifetime()));
        return new IssuedRefreshToken(value, token.getSessionId(), token.getExpiresAt());
    }

    /** @throws BusinessException {@code INVALID_REFRESH_TOKEN} if the token can't be used (any reason) */
    public Rotation rotate(String tokenValue) {
        Instant now = Instant.now();
        RefreshToken current = findCurrentToken(tokenValue, now);

        // 1. Save the next token first. If we crash right after this line, the old token still works.
        String nextValue = SecureTokens.generate();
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
        return new Rotation(current.getUserId(),
                new IssuedRefreshToken(nextValue, next.getSessionId(), next.getExpiresAt()));
    }

    /** Logout: ends the session this token belongs to. Unknown or already-ended tokens are ignored. */
    public void endSession(String tokenValue) {
        RefreshToken token = findByValue(tokenValue);
        if (token != null) {
            endSessions(List.of(token.getSessionId()));
        }
    }

    /** "Sign out everywhere": ends every session of the user. */
    public void endAllSessions(String userId) {
        Query active = Query.query(Criteria.where("user_id").is(userId).and("revoked_at").is(null));
        endSessions(mongo.findDistinct(active, "session_id", RefreshToken.class, String.class));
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
            endSessions(List.of(token.getSessionId()));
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

    /**
     * Ends sessions completely:
     * 1. their refresh tokens are revoked, so no new access token can be made;
     * 2. they are added to {@link EndedSessions}, so the gateway refuses the access tokens already given out.
     */
    private void endSessions(List<String> sessionIds) {
        if (sessionIds.isEmpty()) {
            return;
        }
        Query active = Query.query(Criteria.where("session_id").in(sessionIds).and("revoked_at").is(null));
        mongo.updateMulti(active, new Update().set("revoked_at", Instant.now()), RefreshToken.class);
        endedSessions.addAll(sessionIds);
    }

    /** @return {@code null} if there is no such token */
    private RefreshToken findByValue(String tokenValue) {
        if (tokenValue == null || tokenValue.isBlank()) {
            return null;
        }
        return tokens.findByTokenHash(Hashing.sha256Hex(tokenValue)).orElse(null);
    }

    /** One answer for every failure: the client only needs to know "sign in again". */
    private BusinessException sessionEnded() {
        return new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
    }
}
