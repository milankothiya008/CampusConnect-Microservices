package com.campusconnect.userservice.auth.jwt;


import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        long accessTokenExpiration,
        long refreshTokenExpiration
) {}
