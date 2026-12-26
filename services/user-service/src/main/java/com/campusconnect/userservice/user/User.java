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

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Document("users")
@CompoundIndex(name = "department_batch", def = "{'department_code': 1, 'batch_code': 1}")
public class User extends SoftDeleteEntity {

    @Id
    private String id;

    private String name;

    @Indexed(unique = true)
    private String email;

    @Field("password_hash")
    private String passwordHash;

    private Role role;

    @Field("department_code")
    private String departmentCode;

    @Field("batch_code")
    private String batchCode;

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

    private Theme theme;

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
