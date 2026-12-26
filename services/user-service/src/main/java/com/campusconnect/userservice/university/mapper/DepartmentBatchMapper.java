package com.campusconnect.userservice.university.mapper;

import com.campusconnect.userservice.university.dto.BatchResponse;
import com.campusconnect.userservice.university.dto.DepartmentResponse;
import com.campusconnect.userservice.university.model.Batch;
import com.campusconnect.userservice.university.model.Department;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DepartmentBatchMapper {

    DepartmentResponse toResponse(Department department);

    BatchResponse toResponse(Batch batch);
}
