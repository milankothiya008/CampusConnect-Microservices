package com.campusconnect.userservice.admin;

import com.campusconnect.userservice.admin.dto.UserAccountResponse;
import com.campusconnect.userservice.audit.AuditAction;
import com.campusconnect.userservice.audit.AuditLog;
import com.campusconnect.userservice.audit.AuditTargetType;
import com.campusconnect.userservice.auth.refreshtoken.RefreshTokenService;
import com.campusconnect.userservice.common.api.PageResponse;
import com.campusconnect.userservice.common.api.Paging;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.user.CurrentUserService;
import com.campusconnect.userservice.user.Role;
import com.campusconnect.userservice.user.User;
import com.campusconnect.userservice.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** The admin's view of user accounts: search, activate, deactivate (SRS R2.3). */
@Service
@RequiredArgsConstructor
public class UserAccountService {

    private final UserRepository users;
    private final UserAccountMapper mapper;
    private final RefreshTokenService refreshTokens;
    private final CurrentUserService currentUser;
    private final AuditLog auditLog;

    /** {@code search}: part of a name or an email, any case; empty = every account. Sorted by name. */
    public PageResponse<UserAccountResponse> search(String search, int page, int size) {
        PageRequest request = Paging.of(page, size, Sort.by("name"));
        Page<User> found;
        if (search == null || search.isBlank()) {
            found = users.findByDeletedFalse(request);
        } else {
            // quote(): the text is searched as typed. ".*" finds a literal ".*", not every account.
            found = users.searchByNameOrEmail(Pattern.quote(search.trim()), request);
        }

        List<UserAccountResponse> items = new ArrayList<>();
        for (User user : found.getContent()) {
            items.add(mapper.toResponse(user));
        }
        return PageResponse.of(items, found);
    }

    /**
     * Deactivating ends every session at once; the user's last access token stops working here at once
     * and elsewhere within 15 minutes (F04 D3). Setting the state it already has changes nothing.
     */
    public UserAccountResponse changeStatus(String userId, boolean active) {
        User user = users.findByIdAndDeletedFalse(userId).orElse(null);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        if (user.getRole() == Role.ADMIN) {
            throw new BusinessException(ErrorCode.CANNOT_CHANGE_ADMIN); // nobody could manage the system any more
        }
        if (user.isActive() == active) {
            return mapper.toResponse(user);
        }

        // Order matters: first "inactive", so a refresh racing with us is already refused; then end sessions.
        users.setActive(userId, active);
        if (!active) {
            refreshTokens.endAllSessions(userId);
        }

        AuditAction action = active ? AuditAction.ACCOUNT_ACTIVATED : AuditAction.ACCOUNT_DEACTIVATED;
        auditLog.recordChange(currentUser.getCurrentUserId(), action, AuditTargetType.USER, userId,
                stateName(user.isActive()), stateName(active));
        return mapper.toResponse(users.findById(userId).orElseThrow());
    }

    private static String stateName(boolean active) {
        return active ? "active" : "inactive";
    }
}
