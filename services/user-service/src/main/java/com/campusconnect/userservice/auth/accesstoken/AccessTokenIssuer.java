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
import java.util.UUID;

/**
 * Creates signed access tokens (JWTs). The only class that decides what a token contains (F02 D5).
 *
 * <p>Claims, all standard except {@code role}:
 * <pre>
 * iss  urn:campusconnect:user-service   who made it
 * aud  campusconnect-api                who it is for
 * sub  the user id                      who it is about
 * role STUDENT / FACULTY / ADMIN        the one thing every service needs for authorization
 * jti  random id                        tells tokens apart, e.g. in logs
 * iat, exp                              issued at, expires at (15 minutes later)
 * </pre>
 * No email or name: a JWT is only base64, readable by anyone who holds it, so it carries no personal data.
 */
@Component
@RequiredArgsConstructor
public class AccessTokenIssuer {

    static final String ROLE_CLAIM = "role";

    private final JwtEncoder encoder;
    private final SigningKeys keys;
    private final AuthProperties properties;

    public record AccessToken(String value, Duration validFor) {
    }

    public AccessToken issue(User user) {
        AuthProperties.AccessTokenSettings settings = properties.accessToken();
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(settings.issuer())
                .audience(List.of(settings.audience()))
                .subject(user.getId())
                .claim(ROLE_CLAIM, user.getRole().name())
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(settings.ttl()))
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                .type("JWT")
                .keyId(keys.currentKeyId())
                .build();

        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(token, settings.ttl());
    }
}
