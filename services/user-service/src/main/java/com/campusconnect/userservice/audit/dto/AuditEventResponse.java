package com.campusconnect.userservice.audit.dto;

import com.campusconnect.userservice.audit.model.AuditAction;
import com.campusconnect.userservice.audit.model.AuditTargetType;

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
