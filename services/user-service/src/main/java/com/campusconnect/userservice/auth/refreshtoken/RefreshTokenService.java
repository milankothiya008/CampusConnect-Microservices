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
        AuthProperties.RefreshTokenSettings settings = properties.refreshToken();
        RefreshToken token = tokens.insert(RefreshToken.startSession(
                userId, Hashing.sha256Hex(value), Instant.now(), settings.ttl(), settings.sessionMaxLifetime()));
        return new IssuedRefreshToken(value, token.getSessionId(), token.getExpiresAt());
    }

    public RefreshTokenRotation rotate(String tokenValue) {
        Instant now = Instant.now();
        RefreshToken current = findCurrentToken(tokenValue, now);

        String nextValue = SecureTokens.generate();
        RefreshToken next = tokens.insert(current.nextInSession(Hashing.sha256Hex(nextValue), now, properties.refreshToken().ttl()));

        if (!markUsed(current, now)) {
            tokens.delete(next);
            RefreshToken latest = tokens.findById(current.getId()).orElse(null);
            if (latest != null && latest.isUsed()) {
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
        if (token == null || token.isRevoked() || token.isExpired(now)) {
            throw invalidRefreshToken();
        }
        if (token.isUsed()) {
            endSessionOfReusedToken(token, now);
            throw invalidRefreshToken();
        }
        return token;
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
