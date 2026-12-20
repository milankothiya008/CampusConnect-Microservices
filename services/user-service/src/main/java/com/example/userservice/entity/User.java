
package com.example.userservice.entity;

import com.example.userservice.enums.AccountType;
import com.example.userservice.enums.GlobalRole;

import lombok.*;
import lombok.experimental.SuperBuilder;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

@SuperBuilder
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Document(collection = "users")
public class User extends SoftDeleteEntity {

    @Id
    private String id;

    private String name;

    @Indexed(unique = true)
    private String email;

    @Field(value = "password_hash", write = Field.Write.NON_NULL)
    private String passwordHash;

    @Field(value = "account_type", write = Field.Write.NON_NULL)
    private AccountType accountType;

    @Field(value = "global_role", write = Field.Write.NON_NULL)
    private GlobalRole globalRole;

    @Field(value = "department_code", write = Field.Write.NON_NULL)
    private String departmentCode;

    @Field(value = "batch_code", write = Field.Write.NON_NULL)
    private String batchCode;

    @Field(value = "avatar_url", write = Field.Write.NON_NULL)
    private String avatarUrl;

    @Indexed(unique = true, sparse = true)
    @Field(write = Field.Write.NON_NULL)
    private String phone;

    @Builder.Default
    @Field("email_verified")
    private boolean emailVerified = false;

    @Builder.Default
    @Field("is_active")
    private boolean active = true;

    @Builder.Default
    @Field("email_preference")
    private boolean emailPreference = true;

    @Field(value = "department_id", write = Field.Write.NON_NULL)
    private String departmentId;

    @Field(value = "batch_id", write = Field.Write.NON_NULL)
    private String batchId;
}
