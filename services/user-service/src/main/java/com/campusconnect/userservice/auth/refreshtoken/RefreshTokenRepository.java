package com.campusconnect.userservice.auth.refreshtoken;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

/** Lookups only. Updates that must be atomic are done with MongoTemplate in {@link RefreshTokenService}. */
interface RefreshTokenRepository extends MongoRepository<RefreshToken, String> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
