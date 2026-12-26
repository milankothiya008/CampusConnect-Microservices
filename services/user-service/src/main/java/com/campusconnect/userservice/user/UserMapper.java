package com.campusconnect.userservice.user;

import com.campusconnect.userservice.user.dto.UserResponse;
import com.campusconnect.userservice.user.dto.PublicProfileResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserMapper {

    @Mapping(target = "theme", defaultValue = "SYSTEM")
    UserResponse toResponse(User user);

    PublicProfileResponse toPublicProfile(User user);
}
