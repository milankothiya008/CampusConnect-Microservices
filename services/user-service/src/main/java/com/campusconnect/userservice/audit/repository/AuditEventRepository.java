package com.campusconnect.userservice.audit.repository;

import com.campusconnect.userservice.audit.model.AuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AuditEventRepository extends MongoRepository<AuditEvent, String> {

    Page<AuditEvent> findByTargetId(String targetId, Pageable pageable);
}
