package com.campusconnect.userservice.audit.dto;

import com.campusconnect.userservice.audit.AuditAction;
import com.campusconnect.userservice.audit.AuditTargetType;

import java.time.Instant;

public record AuditEventResponse(
        String id,
        Instant occurredAt,
        String actorId,
        AuditAction action,
        AuditTargetType targetType,
        String targetId,
        String fromState,
        String toState
) {
}
