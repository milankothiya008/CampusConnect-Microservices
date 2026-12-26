package com.campusconnect.userservice.auth.accesstoken;

import com.campusconnect.userservice.auth.AuthProperties;
import com.campusconnect.userservice.auth.refreshtoken.EndedSessions;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/** Spring Security's standard JWT classes, set up with our key and rules (F02 D2). */
@Configuration
class AccessTokenConfig {

    /** Signs tokens with the private key. */
    @Bean
    JwtEncoder jwtEncoder(TokenSigningKey key) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key.getJwk())));
    }

    /**
     * Checks every incoming token:
     * <ol>
     *   <li>the signature: RS256, by our public key (only RS256: a token can't choose "none" or another algorithm);</li>
     *   <li>{@code exp}: not expired (Spring's default check, with 60 seconds of tolerance for clocks);</li>
     *   <li>{@code iss} and {@code aud}: made by us, for our API;</li>
     *   <li>{@code sid}: its session hasn't ended. Sign-out stops a token at once, not when it expires (F02 D10).</li>
     * </ol>
     */
    @Bean
    JwtDecoder jwtDecoder(TokenSigningKey key, AuthProperties properties, EndedSessions endedSessions) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(key.getPublicKey())
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(
                new JwtIssuerValidator(properties.accessToken().issuer()),
                new JwtAudienceValidator(properties.accessToken().audience()),
                new JwtClaimValidator<String>(AccessTokenIssuer.SESSION_CLAIM,
                        sessionId -> sessionId != null && !endedSessions.contains(sessionId))));
        return decoder;
    }

    /**
     * Turns a checked token into the signed-in user: the {@code sub} claim becomes the user id (the default),
     * and the {@code role} claim becomes an authority such as {@code ROLE_STUDENT}, for {@code hasRole(...)}.
     */
    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName(AccessTokenIssuer.ROLE_CLAIM);
        roles.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }
}
