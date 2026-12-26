package com.campusconnect.userservice.audit.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;

@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Document("audit_events")
public class AuditEvent {

    @Id
    private String id;

    @Indexed
    @Field("occurred_at")
    private Instant occurredAt;

    @Field("actor_id")
    private String actorId;

    private AuditAction action;

    @Field("target_type")
    private AuditTargetType targetType;

    @Indexed
    @Field("target_id")
    private String targetId;

    @Field("from_state")
    private String fromState;

    @Field("to_state")
    private String toState;
}
