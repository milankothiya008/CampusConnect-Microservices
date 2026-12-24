package com.campusconnect.userservice.user;

import com.campusconnect.userservice.user.dto.UserProfileResponse;
import com.campusconnect.userservice.user.dto.UserResponse;
import org.mapstruct.Mapper;

/** Entity to response DTO. MapStruct generates the code at compile time (see target/generated-sources). */
@Mapper(componentModel = "spring")
public interface UserMapper {

    UserResponse toResponse(User user);

    UserProfileResponse toProfileResponse(User user);
}
