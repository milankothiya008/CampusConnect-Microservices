package com.campusconnect.userservice.auth.accesstoken;

import com.campusconnect.userservice.auth.AuthProperties;
import com.campusconnect.userservice.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Creates signed access tokens (JWTs). The only class that decides what a token contains (F02 D5).
 *
 * <p>Claims, all standard except {@code role}:
 * <pre>
 * iss  urn:campusconnect:user-service   who made it
 * aud  campusconnect-api                who it is for
 * sub  the user id                      who it is about
 * role STUDENT / FACULTY / ADMIN        what the user may do (authorization)
 * department CE, IT...                  for department rules, e.g. "this drive is for CE only"
 * batch 24, 25... (students only)       for batch rules, e.g. "final-year students only"
 * sid  the session (one login)         sign-out ends the session, and its tokens stop working (F02 D10)
 * iat, exp                              issued at, expires at (15 minutes later)
 * </pre>
 * No email or name: a JWT is only base64, readable by anyone who holds it, so it carries no personal data.
 * Department and batch come from the email address, which never changes, so they can't go out of date.
 */
@Component
@RequiredArgsConstructor
public class AccessTokenIssuer {

    static final String ROLE_CLAIM = "role";
    static final String DEPARTMENT_CLAIM = "department";
    static final String BATCH_CLAIM = "batch";
    static final String SESSION_CLAIM = "sid";

    private final JwtEncoder encoder;
    private final TokenSigningKey key;
    private final AuthProperties properties;

    public record AccessToken(String value, Duration validFor) {
    }

    /** @param sessionId the session (login) the token belongs to */
    public AccessToken issue(User user, String sessionId) {
        AuthProperties.AccessTokenSettings settings = properties.accessToken();
        Instant now = Instant.now();

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(settings.issuer())
                .audience(List.of(settings.audience()))
                .subject(user.getId())
                .claim(ROLE_CLAIM, user.getRole().name())
                .claim(SESSION_CLAIM, sessionId)
                .issuedAt(now)
                .expiresAt(now.plus(settings.ttl()));
        // The admin has no department, and only students have a batch.
        if (user.getDepartmentCode() != null) {
            claims.claim(DEPARTMENT_CLAIM, user.getDepartmentCode());
        }
        if (user.getBatchCode() != null) {
            claims.claim(BATCH_CLAIM, user.getBatchCode());
        }
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                .type("JWT")
                .keyId(key.getId())
                .build();

        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new AccessToken(token, settings.ttl());
    }
}
