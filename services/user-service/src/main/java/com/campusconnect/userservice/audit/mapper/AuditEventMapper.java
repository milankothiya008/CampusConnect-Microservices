package com.campusconnect.userservice.audit.mapper;

import com.campusconnect.userservice.audit.dto.AuditEventResponse;
import com.campusconnect.userservice.audit.model.AuditEvent;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AuditEventMapper {

    AuditEventResponse toResponse(AuditEvent event);
}
