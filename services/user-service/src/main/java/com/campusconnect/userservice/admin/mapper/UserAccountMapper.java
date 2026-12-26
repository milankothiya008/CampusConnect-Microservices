package com.campusconnect.userservice.admin.mapper;

import com.campusconnect.userservice.admin.dto.UserAccountResponse;
import com.campusconnect.userservice.user.model.User;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserAccountMapper {

    UserAccountResponse toResponse(User user);
}
