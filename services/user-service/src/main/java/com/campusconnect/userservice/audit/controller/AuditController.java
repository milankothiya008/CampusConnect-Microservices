package com.campusconnect.userservice.audit.controller;

import com.campusconnect.userservice.audit.dto.AuditEventResponse;
import com.campusconnect.userservice.audit.service.AuditLog;
import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.common.api.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/audit-events")
@RequiredArgsConstructor
public class AuditController {

    private final AuditLog auditLog;

    @GetMapping
    public ApiResponse<PageResponse<AuditEventResponse>> findEvents(
            @RequestParam(required = false) String targetId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.of("Audit events loaded.", auditLog.findEvents(targetId, page, size));
    }
}
