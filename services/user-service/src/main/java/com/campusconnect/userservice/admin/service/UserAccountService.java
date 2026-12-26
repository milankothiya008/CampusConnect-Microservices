package com.campusconnect.userservice.admin.service;

import com.campusconnect.userservice.admin.dto.UserAccountResponse;
import com.campusconnect.userservice.admin.mapper.UserAccountMapper;
import com.campusconnect.userservice.audit.model.AuditAction;
import com.campusconnect.userservice.audit.model.AuditTargetType;
import com.campusconnect.userservice.audit.service.AuditLog;
import com.campusconnect.userservice.auth.service.RefreshTokenService;
import com.campusconnect.userservice.common.api.PageResponse;
import com.campusconnect.userservice.common.api.Paging;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.user.model.Role;
import com.campusconnect.userservice.user.model.User;
import com.campusconnect.userservice.user.repository.UserRepository;
import com.campusconnect.userservice.user.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class UserAccountService {

    private final UserRepository users;
    private final UserAccountMapper mapper;
    private final RefreshTokenService refreshTokens;
    private final CurrentUserService currentUser;
    private final AuditLog auditLog;

    public PageResponse<UserAccountResponse> search(String search, int page, int size) {
        PageRequest request = Paging.of(page, size, Sort.by("name"));
        Page<User> found;
        if (search == null || search.isBlank()) {
            found = users.findByDeletedFalse(request);
        } else {
            found = users.searchByNameOrEmail(Pattern.quote(search.trim()), request);
        }

        List<UserAccountResponse> items = new ArrayList<>();
        for (User user : found.getContent()) {
            items.add(mapper.toResponse(user));
        }
        return PageResponse.of(items, found);
    }

    public UserAccountResponse changeStatus(String userId, boolean active) {
        User user = users.findByIdAndDeletedFalse(userId).orElse(null);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        if (user.getRole() == Role.ADMIN) {
            throw new BusinessException(ErrorCode.CANNOT_CHANGE_ADMIN);
        }
        if (user.isActive() == active) {
            return mapper.toResponse(user);
        }

        users.setActive(userId, active);
        if (!active) {
            refreshTokens.endAllSessions(userId);
        }

        AuditAction action = active ? AuditAction.ACCOUNT_ACTIVATED : AuditAction.ACCOUNT_DEACTIVATED;
        auditLog.recordChange(currentUser.getCurrentUserId(), action, AuditTargetType.USER, userId,
                statusLabel(user.isActive()), statusLabel(active));
        return mapper.toResponse(users.findById(userId).orElseThrow());
    }

    private static String statusLabel(boolean active) {
        return active ? "active" : "inactive";
    }
}
