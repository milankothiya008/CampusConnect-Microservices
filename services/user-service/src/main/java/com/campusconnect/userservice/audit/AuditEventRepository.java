package com.campusconnect.userservice.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

interface AuditEventRepository extends MongoRepository<AuditEvent, String> {

    Page<AuditEvent> findByTargetId(String targetId, Pageable pageable);
}
