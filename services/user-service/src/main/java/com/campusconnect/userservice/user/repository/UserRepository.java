package com.campusconnect.userservice.user.repository;

import com.campusconnect.userservice.user.model.Theme;
import com.campusconnect.userservice.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByEmailAndDeletedFalse(String email);

    Optional<User> findByIdAndDeletedFalse(String id);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    @Query("{ '_id': ?0, 'password_hash': ?1 }")
    @Update("{ '$set': { 'password_hash': ?2 } }")
    long upgradePasswordHash(String userId, String currentHash, String newHash);

    Page<User> findByDeletedFalse(Pageable pageable);

    @Query("{ 'deleted': false, '$or': [ { 'name': { '$regex': ?0, '$options': 'i' } }, { 'email': { '$regex': ?0, '$options': 'i' } } ] }")
    Page<User> searchByNameOrEmail(String regex, Pageable pageable);

    @Query("{ '_id': ?0 }")
    @Update("{ '$set': { 'name': ?1, 'phone': ?2, 'email_preference': ?3, 'theme': ?4 } }")
    long saveProfile(String userId, String name, String phone, boolean emailPreference, Theme theme);

    @Query("{ '_id': ?0 }")
    @Update("{ '$set': { 'avatar_url': ?1 } }")
    long setAvatarUrl(String userId, String avatarUrl);

    @Query("{ 'deleted': false, 'is_active': true, 'role': { '$in': ['STUDENT', 'FACULTY'] }, 'name': { '$regex': ?0, '$options': 'i' } }")
    Page<User> searchPeopleByName(String regex, Pageable pageable);

    @Query("{ '_id': ?0 }")
    @Update("{ '$set': { 'is_active': ?1 } }")
    long setActive(String userId, boolean active);

    @Query("{ '_id': ?0 }")
    @Update("{ '$set': { 'password_hash': ?1 } }")
    long setPasswordHash(String userId, String newHash);
}
