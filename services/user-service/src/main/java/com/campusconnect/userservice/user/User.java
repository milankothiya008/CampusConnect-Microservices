package com.campusconnect.userservice.user;

import com.campusconnect.userservice.common.persistence.SoftDeleteEntity;
import com.campusconnect.userservice.university.email.UniversityIdentity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.Objects;

/**
 * A verified account. Unverified sign-ups never reach this collection: they wait in Redis (F01 decision D7).
 *
 * <p>There are no public setters. A user is created only through {@link #register} and changed only
 * through methods that keep it valid, so no code can build, say, a student without a batch (decision D14).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for Spring Data when it reads from MongoDB
@Document("users")
@CompoundIndex(name = "department_batch", def = "{'department_code': 1, 'batch_code': 1}")
public class User extends SoftDeleteEntity {

    @Id
    private String id;

    private String name;

    /** The unique index is the real guarantee against duplicate accounts, even under concurrent requests (D6). */
    @Indexed(unique = true)
    private String email;

    @Field("password_hash")
    private String passwordHash;

    private Role role;

    @Field("department_code")
    private String departmentCode;

    /** Only students have a batch. */
    @Field("batch_code")
    private String batchCode;

    /** E.164, e.g. {@code +919876543210}; see {@link PhoneNumber}. */
    @Indexed(unique = true)
    private String phone;

    @Field("avatar_url")
    private String avatarUrl;

    @Field("is_active")
    private boolean active;

    @Field("email_preference")
    private boolean emailPreference;

    @Field("email_verified_at")
    private Instant emailVerifiedAt;

    /** {@code null} in accounts created before themes existed; shown as SYSTEM (see UserMapper). */
    private Theme theme;

    /** Creates the account of someone who has just proved they own {@code email}. */
    public static User register(String email, UniversityIdentity identity, String name,
                                String passwordHash, PhoneNumber phone) {
        User user = new User();
        user.email = Objects.requireNonNull(email, "email");
        user.role = identity.role();
        user.departmentCode = identity.departmentCode();
        user.batchCode = identity.batchCode();
        user.name = Objects.requireNonNull(name, "name");
        user.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        user.phone = phone.value();
        user.active = true;
        user.emailPreference = true;
        user.emailVerifiedAt = Instant.now();
        user.theme = Theme.SYSTEM;
        return user;
    }

    /**
     * The one admin account, created at startup from configuration (F04 D1). It has no department, batch
     * or phone, and its email isn't "verified" by a code: whoever configures the service chooses it.
     */
    public static User createAdmin(String email, String name, String passwordHash) {
        User user = new User();
        user.email = Objects.requireNonNull(email, "email");
        user.role = Role.ADMIN;
        user.name = Objects.requireNonNull(name, "name");
        user.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        user.active = true;
        user.emailPreference = true;
        user.theme = Theme.SYSTEM;
        return user;
    }

    /**
     * Changes the fields a user may edit; a {@code null} argument means "leave unchanged".
     * So the phone can be changed but never removed (SRS R1.8): an empty one is refused by validation.
     */
    public void updateProfile(String name, PhoneNumber phone, Boolean emailPreference, Theme theme) {
        if (name != null) {
            this.name = name;
        }
        if (phone != null) {
            this.phone = phone.value();
        }
        if (emailPreference != null) {
            this.emailPreference = emailPreference;
        }
        if (theme != null) {
            this.theme = theme;
        }
    }
}
