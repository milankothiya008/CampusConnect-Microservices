package com.campusconnect.userservice.audit;

import com.campusconnect.userservice.audit.dto.AuditEventResponse;
import com.campusconnect.userservice.common.api.PageResponse;
import com.campusconnect.userservice.common.api.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes and reads the audit log (SRS S12). Every feature calls {@link #record} right after it has made
 * an important change.
 *
 * <p>The entry is written after the change, without a transaction. If the service crashed between the two,
 * the change would be done but not logged; F09 (outbox) will make this exact. Until then, it's the simple
 * and usual trade-off.
 */
@Service
@RequiredArgsConstructor
public class AuditLog {

    /** The actor of changes nobody made by hand, such as the admin account created at startup. */
    public static final String SYSTEM = "system";

    private final AuditEventRepository events;
    private final AuditEventMapper mapper;

    /** A change with no "before" and "after" worth writing down, e.g. "password reset". */
    public void record(String actorId, AuditAction action, AuditTargetType targetType, String targetId) {
        recordChange(actorId, action, targetType, targetId, null, null);
    }

    /** A change from one state to another, e.g. an account going from "active" to "inactive". */
    public void recordChange(String actorId, AuditAction action, AuditTargetType targetType, String targetId,
                             String fromState, String toState) {
        AuditEvent event = AuditEvent.builder()
                .occurredAt(Instant.now())
                .actorId(actorId)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .fromState(fromState)
                .toState(toState)
                .build();
        events.insert(event);
    }

    /** Newest first. {@code targetId} {@code null} means every entry. */
    public PageResponse<AuditEventResponse> find(String targetId, int page, int size) {
        PageRequest request = Paging.of(page, size, Sort.by(Sort.Direction.DESC, "occurredAt"));
        Page<AuditEvent> found;
        if (targetId == null || targetId.isBlank()) {
            found = events.findAll(request);
        } else {
            found = events.findByTargetId(targetId, request);
        }

        List<AuditEventResponse> items = new ArrayList<>();
        for (AuditEvent event : found.getContent()) {
            items.add(mapper.toResponse(event));
        }
        return PageResponse.of(items, found);
    }
}
