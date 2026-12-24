package com.campusconnect.userservice.user;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.user.dto.UpdateProfileRequest;
import com.campusconnect.userservice.user.dto.UserProfileResponse;
import com.campusconnect.userservice.user.dto.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;

    public UserResponse getUser() {
        return userMapper.toResponse(currentUserService.getCurrentUser());
    }

    public UserProfileResponse updateMyProfile(UpdateProfileRequest request) {
        User user = currentUserService.getCurrentUser();
        PhoneNumber phone = request.phone() == null ? null : PhoneNumber.of(request.phone());
        user.updateProfile(request.name(), phone, request.emailPreference());
        try {
            return userMapper.toProfileResponse(userRepository.save(user));
        } catch (DuplicateKeyException phoneTaken) {
            throw new BusinessException(ErrorCode.PHONE_ALREADY_IN_USE);
        }
    }
}
