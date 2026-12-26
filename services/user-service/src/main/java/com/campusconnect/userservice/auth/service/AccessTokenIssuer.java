package com.campusconnect.userservice.auth.service;

import com.campusconnect.userservice.auth.config.AuthProperties;
import com.campusconnect.userservice.auth.config.TokenSigningKey;
import com.campusconnect.userservice.auth.model.AccessToken;
import com.campusconnect.userservice.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AccessTokenIssuer {

    public static final String ROLE_CLAIM = "role";
    static final String DEPARTMENT_CLAIM = "department";
    static final String BATCH_CLAIM = "batch";
    static final String SESSION_CLAIM = "sid";

    private final JwtEncoder encoder;
    private final TokenSigningKey key;
    private final AuthProperties properties;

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
