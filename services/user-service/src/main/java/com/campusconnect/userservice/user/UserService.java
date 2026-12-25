package com.campusconnect.userservice.user;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.user.dto.UpdateProfileRequest;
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

    public UserResponse getMyProfile() {
        return userMapper.toResponse(currentUserService.getCurrentUser());
    }

    public UserResponse updateMyProfile(UpdateProfileRequest request) {
        User user = currentUserService.getCurrentUser();
        PhoneNumber phone = request.phone() == null ? null : PhoneNumber.of(request.phone());
        user.updateProfile(request.name(), phone, request.emailPreference(), request.theme());
        try {
            userRepository.saveProfile(user.getId(), user.getName(), user.getPhone(), user.isEmailPreference(),
                    user.getTheme());
            return userMapper.toResponse(user);
        } catch (DuplicateKeyException phoneTaken) {
            throw new BusinessException(ErrorCode.PHONE_ALREADY_IN_USE);
        }
    }
}
