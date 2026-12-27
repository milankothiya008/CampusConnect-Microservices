package com.campusconnect.userservice.user.service;

import com.campusconnect.userservice.common.api.PageResponse;
import com.campusconnect.userservice.common.api.Paging;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.user.dto.PublicProfileResponse;
import com.campusconnect.userservice.user.mapper.UserMapper;
import com.campusconnect.userservice.user.model.Role;
import com.campusconnect.userservice.user.model.User;
import com.campusconnect.userservice.user.repository.UserFilter;
import com.campusconnect.userservice.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PeopleService {

    private static final int MIN_NAME_LENGTH = 2;
    private static final List<Role> PEOPLE_ROLES = List.of(Role.STUDENT, Role.FACULTY);

    private final UserRepository users;
    private final UserMapper mapper;

    public PageResponse<PublicProfileResponse> search(String name, String email, Role role,
                                                      List<String> departmentCodes, int page, int size) {
        boolean hasName = StringUtils.hasText(name);
        boolean hasEmail = StringUtils.hasText(email);
        if (!hasName && !hasEmail) {
            throw new BusinessException(ErrorCode.INVALID_PARAMETER,
                    "Enter at least 2 letters of the name, or a full email address.");
        }
        if (hasName && name.trim().length() < MIN_NAME_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_PARAMETER, "Enter at least 2 letters of the name.");
        }
        if (role == Role.ADMIN) {
            throw new BusinessException(ErrorCode.INVALID_PARAMETER, "Search for students or faculty.");
        }

        UserFilter filter = UserFilter.builder()
                .nameContains(name)
                .email(email)
                .roles(role == null ? PEOPLE_ROLES : List.of(role))
                .departmentCodes(departmentCodes)
                .active(true)
                .build();
        Page<User> found = users.search(filter, Paging.of(page, size, Sort.by("name")));

        List<PublicProfileResponse> items = new ArrayList<>();
        for (User user : found.getContent()) {
            items.add(mapper.toPublicProfile(user));
        }
        return PageResponse.of(items, found);
    }

    public PublicProfileResponse getProfile(String userId) {
        User user = users.findByIdAndDeletedFalse(userId).orElse(null);
        if (user == null || !user.isActive() || user.getRole() == Role.ADMIN) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return mapper.toPublicProfile(user);
    }
}
