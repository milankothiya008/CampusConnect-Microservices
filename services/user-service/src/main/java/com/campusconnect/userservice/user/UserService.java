package com.campusconnect.userservice.user;

import com.campusconnect.userservice.user.dto.UpdateProfileRequest;
import com.campusconnect.userservice.user.dto.UserProfileResponse;
import com.campusconnect.userservice.user.dto.UserResponse;


import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public UserResponse getUser() {

        User user = currentUserService.getCurrentUser();

        return userMapper.toResponse(user);
    }

    @Transactional
    public UserProfileResponse updateMyProfile(
            UpdateProfileRequest request
    )
    {

        User user = currentUserService.getCurrentUser();

        userMapper.updateProfile(request, user);

        User updatedUser = userRepository.save(user);

        return userMapper.toProfileResponse(updatedUser);
    }
}
