package com.campusconnect.userservice.audit.service;

import com.campusconnect.userservice.audit.dto.AuditEventResponse;
import com.campusconnect.userservice.audit.mapper.AuditEventMapper;
import com.campusconnect.userservice.audit.model.AuditAction;
import com.campusconnect.userservice.audit.model.AuditEvent;
import com.campusconnect.userservice.audit.model.AuditTargetType;
import com.campusconnect.userservice.audit.repository.AuditEventRepository;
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

@Service
@RequiredArgsConstructor
public class AuditLog {

    public static final String SYSTEM = "system";

    private final AuditEventRepository events;
    private final AuditEventMapper mapper;

    public void record(String actorId, AuditAction action, AuditTargetType targetType, String targetId) {
        recordChange(actorId, action, targetType, targetId, null, null);
    }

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

    public PageResponse<AuditEventResponse> findEvents(String targetId, int page, int size) {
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
