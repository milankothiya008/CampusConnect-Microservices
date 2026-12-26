package com.campusconnect.userservice.auth.refreshtoken;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Document("refresh_tokens")
public class RefreshToken {

    @Id
    private String id;

    @Indexed(unique = true)
    @Field("token_hash")
    private String tokenHash;

    @Indexed
    @Field("user_id")
    private String userId;

    @Indexed
    @Field("session_id")
    private String sessionId;

    @Field("created_at")
    private Instant createdAt;

    @Indexed(name = "expires_at_ttl", expireAfter = "0s")
    @Field("expires_at")
    private Instant expiresAt;

    @Field("session_expires_at")
    private Instant sessionExpiresAt;

    @Field("used_at")
    private Instant usedAt;

    @Field("revoked_at")
    private Instant revokedAt;
}
