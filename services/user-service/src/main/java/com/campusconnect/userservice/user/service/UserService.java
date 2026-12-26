package com.campusconnect.userservice.user.service;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.user.dto.UpdateProfileRequest;
import com.campusconnect.userservice.user.dto.UserResponse;
import com.campusconnect.userservice.user.mapper.UserMapper;
import com.campusconnect.userservice.user.model.PhoneNumber;
import com.campusconnect.userservice.user.model.User;
import com.campusconnect.userservice.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;

    public UserResponse getMyProfile() {
        return userMapper.toResponse(currentUserService.getCurrentUser());
    }

    public UserResponse updateMyProfile(UpdateProfileRequest request) {
        User user = currentUserService.getCurrentUser();
        applyProfileChanges(user, request);
        try {
            userRepository.saveProfile(user.getId(), user.getName(), user.getPhone(), user.isEmailPreference(),
                    user.getTheme());
            return userMapper.toResponse(user);
        } catch (DuplicateKeyException phoneTaken) {
            throw new BusinessException(ErrorCode.PHONE_ALREADY_IN_USE);
        }
    }

    private static void applyProfileChanges(User user, UpdateProfileRequest request) {
        if (request.name() != null) {
            user.setName(request.name());
        }
        if (request.phone() != null) {
            user.setPhone(PhoneNumber.of(request.phone()).value());
        }
        if (request.emailPreference() != null) {
            user.setEmailPreference(request.emailPreference());
        }
        if (request.theme() != null) {
            user.setTheme(request.theme());
        }
    }
}
