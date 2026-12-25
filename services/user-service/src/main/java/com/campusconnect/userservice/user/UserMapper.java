package com.campusconnect.userservice.user;

import com.campusconnect.userservice.user.dto.UserResponse;
import com.campusconnect.userservice.user.dto.PublicProfileResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * Entity to response DTO. MapStruct writes the code at compile time (see target/generated-sources).
 *
 * <p>{@code ERROR}: if a DTO field has no matching entity field, the build fails, instead of the API
 * quietly returning {@code null}.
 *
 * <p>Only this direction is mapped. Creating a user goes through {@link User#register}, because that
 * method enforces rules, and a generated mapper would just copy fields past them (F01 decision D14).
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserMapper {

    /** Accounts created before themes existed have none stored: they show the default. */
    @Mapping(target = "theme", defaultValue = "SYSTEM")
    UserResponse toResponse(User user);

    PublicProfileResponse toPublicProfile(User user);
}
