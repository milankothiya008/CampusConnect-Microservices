package com.example.userservice.mapper;

import com.example.userservice.dto.response.UserResponse;
import com.example.userservice.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getAccountType(),
                user.getGlobalRole()
        );
    }
}