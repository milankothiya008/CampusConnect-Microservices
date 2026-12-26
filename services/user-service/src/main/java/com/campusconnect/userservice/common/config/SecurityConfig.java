package com.campusconnect.userservice.common.config;

import com.campusconnect.userservice.common.error.SecurityErrorHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import java.util.ArrayList;
import java.util.List;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /** Endpoints a visitor must reach without a (valid) access token. */
    private static final String[] PUBLIC_ENDPOINTS = {
            "/api/v1/auth/register",
            "/api/v1/auth/verify-email",
            "/api/v1/auth/resend-verification",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",       // the access token has usually expired by then
            "/api/v1/auth/logout",        // must work even with an expired access token
            "/api/v1/auth/password-reset/**", // forgot password: the user can't sign in
            "/.well-known/jwks.json",     // our public keys, for other services
            "/actuator/health",
            "/actuator/health/**"
    };

    private final SecurityErrorHandler securityErrorHandler;
    private final JwtAuthenticationConverter jwtAuthenticationConverter;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        List<RequestMatcher> publicPaths = new ArrayList<>();
        for (String path : PUBLIC_ENDPOINTS) {
            publicPaths.add(PathPatternRequestMatcher.pathPattern(path));
        }
        RequestMatcher publicEndpoints = new OrRequestMatcher(publicPaths);
        http
                // No server-side sessions: every request carries its own proof, so any instance can serve it (F01 D16).
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF = another website making the browser send our cookies. Every endpoint that reads or changes
                // user data needs a bearer token, which a browser never adds by itself. The cookie-only endpoints
                // (/refresh, /logout) give another site nothing: it can't read the answer (F02 D9).
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(publicEndpoints).permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                // Spring Security's standard resource server checks "Authorization: Bearer <JWT>" on every
                // request, with the JwtDecoder from auth.accesstoken.AccessTokenConfig (F02 D2).
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .bearerTokenResolver(ignoreTokensOn(publicEndpoints))
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler));
        return http.build();
    }

    /**
     * Public endpoints ignore the Authorization header. Otherwise an expired token that the client sends
     * out of habit would make even {@code /refresh} answer 401, the one call meant to fix that.
     */
    private static BearerTokenResolver ignoreTokensOn(RequestMatcher publicEndpoints) {
        DefaultBearerTokenResolver standard = new DefaultBearerTokenResolver();
        return request -> {
            if (publicEndpoints.matches(request)) {
                return null; // as if no token was sent
            }
            return standard.resolve(request);
        };
    }
}
