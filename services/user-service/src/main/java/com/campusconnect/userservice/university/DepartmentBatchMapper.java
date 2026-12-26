package com.campusconnect.userservice.university;

import com.campusconnect.userservice.university.dto.BatchResponse;
import com.campusconnect.userservice.university.dto.DepartmentResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
interface DepartmentBatchMapper {

    DepartmentResponse toResponse(Department department);

    BatchResponse toResponse(Batch batch);
}
