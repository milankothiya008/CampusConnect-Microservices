package com.campusconnect.userservice.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    Page<User> findByDeletedFalse(Pageable pageable);

    /**
     * Accounts whose name or email contains the text, ignoring case (admin search, F04 D4).
     *
     * @param regex already escaped with {@code Pattern.quote}, so {@code .*} is searched as text
     */
    @Query("{ 'deleted': false, '$or': [ { 'name': { '$regex': ?0, '$options': 'i' } }, { 'email': { '$regex': ?0, '$options': 'i' } } ] }")
    Page<User> searchByNameOrEmail(String regex, Pageable pageable);

    /**
     * Writes only the fields a user may edit (F05 D1). Saving the whole document instead could undo a change
     * made at the same moment, e.g. write {@code is_active: true} back over the admin's deactivation.
     */
    @Query("{ '_id': ?0 }")
    @Update("{ '$set': { 'name': ?1, 'phone': ?2, 'email_preference': ?3, 'theme': ?4 } }")
    long saveProfile(String userId, String name, String phone, boolean emailPreference, Theme theme);

    /** {@code null} removes the photo. */
    @Query("{ '_id': ?0 }")
    @Update("{ '$set': { 'avatar_url': ?1 } }")
    long setAvatarUrl(String userId, String avatarUrl);

    /**
     * People search (SRS R1.9): active students and faculty whose name contains the text, ignoring case.
     * Never the admin.
     *
     * @param regex already escaped with {@code Pattern.quote}
     */
    @Query("{ 'deleted': false, 'is_active': true, 'role': { '$in': ['STUDENT', 'FACULTY'] }, 'name': { '$regex': ?0, '$options': 'i' } }")
    Page<User> searchPeopleByName(String regex, Pageable pageable);

    /** Activates or deactivates an account. One field: nothing else is overwritten. */
    @Query("{ '_id': ?0 }")
    @Update("{ '$set': { 'is_active': ?1 } }")
    long setActive(String userId, boolean active);

    /** Sets a new password hash (password reset and change, F03). One update of one field: nothing else is overwritten. */
    @Query("{ '_id': ?0 }")
    @Update("{ '$set': { 'password_hash': ?1 } }")
    long setPasswordHash(String userId, String newHash);
}
