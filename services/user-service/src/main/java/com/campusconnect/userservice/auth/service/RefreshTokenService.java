package com.campusconnect.userservice.auth.service;

import com.campusconnect.userservice.auth.config.AuthProperties;
import com.campusconnect.userservice.auth.model.IssuedRefreshToken;
import com.campusconnect.userservice.auth.model.RefreshToken;
import com.campusconnect.userservice.auth.model.RefreshTokenRotation;
import com.campusconnect.userservice.auth.repository.EndedSessionStore;
import com.campusconnect.userservice.auth.repository.RefreshTokenRepository;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.util.Hashing;
import com.campusconnect.userservice.common.util.SecureTokens;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository tokens;
    private final MongoTemplate mongo;
    private final AuthProperties properties;
    private final EndedSessionStore endedSessions;

    public IssuedRefreshToken startSession(String userId) {
        String value = SecureTokens.generate();
        RefreshToken token = tokens.insert(firstTokenOfSession(userId, value, Instant.now()));
        return new IssuedRefreshToken(value, token.getSessionId(), token.getExpiresAt());
    }

    public RefreshTokenRotation rotate(String tokenValue) {
        Instant now = Instant.now();
        RefreshToken current = findCurrentToken(tokenValue, now);

        String nextValue = SecureTokens.generate();
        RefreshToken next = tokens.insert(nextTokenOfSession(current, nextValue, now));

        if (!markUsed(current, now)) {
            tokens.delete(next);
            RefreshToken latest = tokens.findById(current.getId()).orElse(null);
            if (latest != null && isUsed(latest)) {
                endSessionOfReusedToken(latest, now);
            }
            throw invalidRefreshToken();
        }
        return new RefreshTokenRotation(current.getUserId(),
                new IssuedRefreshToken(nextValue, next.getSessionId(), next.getExpiresAt()));
    }

    public void endSession(String tokenValue) {
        RefreshToken token = findByTokenValue(tokenValue);
        if (token != null) {
            endSessions(List.of(token.getSessionId()));
        }
    }

    public void endAllSessions(String userId) {
        Query active = Query.query(Criteria.where("user_id").is(userId).and("revoked_at").is(null));
        endSessions(mongo.findDistinct(active, "session_id", RefreshToken.class, String.class));
    }

    private RefreshToken findCurrentToken(String tokenValue, Instant now) {
        RefreshToken token = findByTokenValue(tokenValue);
        if (token == null || isRevoked(token) || isExpired(token, now)) {
            throw invalidRefreshToken();
        }
        if (isUsed(token)) {
            endSessionOfReusedToken(token, now);
            throw invalidRefreshToken();
        }
        return token;
    }

    private RefreshToken firstTokenOfSession(String userId, String tokenValue, Instant now) {
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setSessionId(UUID.randomUUID().toString());
        token.setSessionExpiresAt(now.plus(properties.refreshToken().sessionMaxLifetime()));
        setHashAndExpiry(token, tokenValue, now);
        return token;
    }

    private RefreshToken nextTokenOfSession(RefreshToken current, String tokenValue, Instant now) {
        RefreshToken next = new RefreshToken();
        next.setUserId(current.getUserId());
        next.setSessionId(current.getSessionId());
        next.setSessionExpiresAt(current.getSessionExpiresAt());
        setHashAndExpiry(next, tokenValue, now);
        return next;
    }

    private void setHashAndExpiry(RefreshToken token, String tokenValue, Instant now) {
        token.setTokenHash(Hashing.sha256Hex(tokenValue));
        token.setCreatedAt(now);
        Instant idleExpiry = now.plus(properties.refreshToken().ttl());
        if (idleExpiry.isBefore(token.getSessionExpiresAt())) {
            token.setExpiresAt(idleExpiry);
        } else {
            token.setExpiresAt(token.getSessionExpiresAt());
        }
    }

    private static boolean isUsed(RefreshToken token) {
        return token.getUsedAt() != null;
    }

    private static boolean isRevoked(RefreshToken token) {
        return token.getRevokedAt() != null;
    }

    private static boolean isExpired(RefreshToken token, Instant now) {
        return !token.getExpiresAt().isAfter(now);
    }

    private void endSessionOfReusedToken(RefreshToken token, Instant now) {
        boolean secondTab = token.getUsedAt().plus(properties.refreshToken().reuseGracePeriod()).isAfter(now);
        if (!secondTab) {
            log.warn("A used refresh token was presented again; ending session {}", token.getSessionId());
            endSessions(List.of(token.getSessionId()));
        }
    }

    private boolean markUsed(RefreshToken token, Instant now) {
        Query stillCurrent = Query.query(Criteria.where("_id").is(token.getId())
                .and("used_at").is(null)
                .and("revoked_at").is(null));
        return mongo.updateFirst(stillCurrent, new Update().set("used_at", now), RefreshToken.class)
                .getModifiedCount() == 1;
    }

    private void endSessions(List<String> sessionIds) {
        if (sessionIds.isEmpty()) {
            return;
        }
        Query active = Query.query(Criteria.where("session_id").in(sessionIds).and("revoked_at").is(null));
        mongo.updateMulti(active, new Update().set("revoked_at", Instant.now()), RefreshToken.class);
        endedSessions.markEnded(sessionIds);
    }

    private RefreshToken findByTokenValue(String tokenValue) {
        if (tokenValue == null || tokenValue.isBlank()) {
            return null;
        }
        return tokens.findByTokenHash(Hashing.sha256Hex(tokenValue)).orElse(null);
    }

    private BusinessException invalidRefreshToken() {
        return new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
    }
}
