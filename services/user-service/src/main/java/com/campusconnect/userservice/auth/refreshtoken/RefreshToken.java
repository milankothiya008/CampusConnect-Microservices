
package com.campusconnect.userservice.auth.refreshtoken;

import com.campusconnect.userservice.common.persistence.BaseEntity;


import lombok.Getter;
import lombok.Setter;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import lombok.Builder;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.LocalDateTime;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Document(collection = "refresh_tokens")
public class RefreshToken extends BaseEntity {

    @Id
    private String id;

    @Indexed(unique = true)
    @Field("token_hash")
    private String tokenHash;

    @Field("expires_at")
    private LocalDateTime expiresAt;

    @Field(value = "revoked_at", write = Field.Write.NON_NULL)
    private LocalDateTime revokedAt;

    @Field(value = "replaced_by_token_hash", write = Field.Write.NON_NULL)
    private String replacedByTokenHash;

    @Indexed
    @Field("user_id")
    private String userId;

    @Builder.Default
    @Field("revoked")
    private boolean revoked = false;
}
