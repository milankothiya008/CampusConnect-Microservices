package com.campusconnect.userservice.audit;

import com.campusconnect.userservice.audit.dto.AuditEventResponse;
import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.common.api.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The audit log, for the admin only (every {@code /api/v1/admin/**} path needs the ADMIN role, see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/audit-events")
@RequiredArgsConstructor
public class AuditController {

    private final AuditLog auditLog;

    /** {@code ?targetId=...} shows the history of one user, department or batch. */
    @GetMapping
    public ApiResponse<PageResponse<AuditEventResponse>> find(
            @RequestParam(required = false) String targetId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.of("Audit events loaded.", auditLog.find(targetId, page, size));
    }
}
