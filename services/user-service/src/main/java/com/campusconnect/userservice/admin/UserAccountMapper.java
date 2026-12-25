package com.campusconnect.userservice.admin;

import com.campusconnect.userservice.admin.dto.UserAccountResponse;
import com.campusconnect.userservice.user.User;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
interface UserAccountMapper {

    UserAccountResponse toResponse(User user);
}
