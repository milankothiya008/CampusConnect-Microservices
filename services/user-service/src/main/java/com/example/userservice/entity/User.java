package com.example.userservice.entity;

import com.example.userservice.enums.AccountType;
import com.example.userservice.enums.GlobalRole;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)// hibernate first fetch data then initiate empty object then return object with data
@SuperBuilder
@Entity
@Table(
        name = "users",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_users_email",
                        columnNames = "email"
                ),
                @UniqueConstraint(
                        name = "uk_users_phone",
                        columnNames = "phone"
                ),
                @UniqueConstraint(
                        name = "uk_users_department_code",
                        columnNames = "department_code"
                )
        }
)
public class User extends SoftDeleteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;


    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 30)
    private AccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "global_role", nullable = false, length = 30)
    private GlobalRole globalRole;

    @Column(name = "department_code", length = 30)
    private String departmentCode;

    @Column(name = "batch_code", length = 30)
    private String batchCode;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = false;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "email_preference", nullable = false)
    private boolean emailPreference = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    private Batch batch;

    @ElementCollection
    @CollectionTable(
            name = "user_blocks",
            joinColumns = @JoinColumn(name = "user_id"),
            uniqueConstraints = {
                    @UniqueConstraint(
                            name = "uk_user_blocks_pair",
                            columnNames = {"user_id", "blocked_user_id"}
                    )
            }
    )
    @Column(name = "blocked_user_id", nullable = false)
    @Builder.Default
    private Set<Long> blockedUsers = new HashSet<>();
}