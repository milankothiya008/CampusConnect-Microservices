package com.campusconnect.userservice.audit;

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

/**
 * One entry of the audit log: who did what, when, to what, and how it changed (SRS S12).
 *
 * <p>Entries are only ever inserted, never updated or deleted: the log must show what really happened.
 */
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for Spring Data when it reads from MongoDB
@AllArgsConstructor(access = AccessLevel.PRIVATE)  // for the builder
@Document("audit_events")
public class AuditEvent {

    @Id
    private String id;

    @Indexed
    @Field("occurred_at")
    private Instant occurredAt;

    /** A user id, or {@link AuditLog#SYSTEM} for changes the service made by itself. */
    @Field("actor_id")
    private String actorId;

    private AuditAction action;

    @Field("target_type")
    private AuditTargetType targetType;

    @Indexed
    @Field("target_id")
    private String targetId;

    /** Short text such as {@code "active"}; {@code null} when there is no "before" (e.g. something created). */
    @Field("from_state")
    private String fromState;

    @Field("to_state")
    private String toState;
}
