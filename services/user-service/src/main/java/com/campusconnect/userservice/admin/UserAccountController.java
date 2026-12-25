package com.campusconnect.userservice.admin;

import com.campusconnect.userservice.admin.dto.ChangeAccountStatusRequest;
import com.campusconnect.userservice.admin.dto.UserAccountResponse;
import com.campusconnect.userservice.common.api.ApiResponse;
import com.campusconnect.userservice.common.api.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** User accounts, for the admin only (every {@code /api/v1/admin/**} path needs the ADMIN role). */
@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
public class UserAccountController {

    private final UserAccountService userAccountService;

    @GetMapping
    public ApiResponse<PageResponse<UserAccountResponse>> search(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.of("Accounts loaded.", userAccountService.search(search, page, size));
    }

    /** A sub-resource for the status: a clear, separate action that is audited (not a generic "edit user"). */
    @PatchMapping("/{userId}/status")
    public ApiResponse<UserAccountResponse> changeStatus(@PathVariable String userId,
                                                         @Valid @RequestBody ChangeAccountStatusRequest request) {
        String message = request.active() ? "Account activated." : "Account deactivated.";
        return ApiResponse.of(message, userAccountService.changeStatus(userId, request.active()));
    }
}
