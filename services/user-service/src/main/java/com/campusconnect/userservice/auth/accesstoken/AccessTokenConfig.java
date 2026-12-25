package com.campusconnect.userservice.auth.accesstoken;

import com.campusconnect.userservice.auth.AuthProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/** Spring Security's standard JWT classes, set up with our keys and rules (F02 D2). */
@Configuration
class AccessTokenConfig {

    @Bean
    JwtEncoder jwtEncoder(SigningKeys keys) {
        return new NimbusJwtEncoder(keys.signingKeySource());
    }

    /**
     * How every incoming token is checked: RS256 signature by one of our keys, not expired, our issuer,
     * our audience. Other services will run the same checks, loading the keys from our JWKS URL instead.
     */
    @Bean
    JwtDecoder jwtDecoder(SigningKeys keys, AuthProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSource(keys.verificationKeySource())
                .jwsAlgorithm(SignatureAlgorithm.RS256) // only RS256: a token can't choose a weaker algorithm
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(
                new JwtIssuerValidator(properties.accessToken().issuer()),
                new JwtAudienceValidator(properties.accessToken().audience())));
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
