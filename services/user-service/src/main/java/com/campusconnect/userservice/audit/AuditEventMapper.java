package com.campusconnect.userservice.audit;

import com.campusconnect.userservice.audit.dto.AuditEventResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
interface AuditEventMapper {

    AuditEventResponse toResponse(AuditEvent event);
}
