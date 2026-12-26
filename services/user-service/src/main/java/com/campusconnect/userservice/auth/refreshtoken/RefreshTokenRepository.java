package com.campusconnect.userservice.auth.refreshtoken;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

interface RefreshTokenRepository extends MongoRepository<RefreshToken, String> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
