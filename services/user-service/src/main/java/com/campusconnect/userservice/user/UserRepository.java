package com.campusconnect.userservice.user;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByEmailAndDeletedFalse(String email);

    Optional<User> findByIdAndDeletedFalse(String id);

    /** Deleted accounts count too: the unique index still holds their email. */
    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    /**
     * Replaces the password hash only if it is still {@code currentHash}, in one atomic update:
     * a password changed in the meantime is never overwritten. Used to upgrade old hashes at sign-in.
     */
    @Query("{ '_id': ?0, 'password_hash': ?1 }")
    @Update("{ '$set': { 'password_hash': ?2 } }")
    long replacePasswordHash(String userId, String currentHash, String newHash);

    /** Sets a new password hash (password reset and change, F03). One update of one field: nothing else is overwritten. */
    @Query("{ '_id': ?0 }")
    @Update("{ '$set': { 'password_hash': ?1 } }")
    long setPasswordHash(String userId, String newHash);
}
