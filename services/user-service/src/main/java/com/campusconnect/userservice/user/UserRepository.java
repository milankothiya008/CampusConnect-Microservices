package com.campusconnect.userservice.user;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByEmailAndDeletedFalse(String email);

    Optional<User> findByIdAndDeletedFalse(String id);

    /** Deleted accounts count too: the unique index still holds their email. */
    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);
}
