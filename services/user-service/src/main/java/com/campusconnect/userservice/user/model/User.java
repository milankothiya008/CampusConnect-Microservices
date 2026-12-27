package com.campusconnect.userservice.user.model;

import com.campusconnect.userservice.common.model.SoftDeleteEntity;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Document("users")
@CompoundIndex(name = "department_batch", def = "{'department_code': 1, 'batch_code': 1}")
@CompoundIndex(name = "role_active", def = "{'role': 1, 'is_active': 1}")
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
}
