package com.campusconnect.userservice.password.service;

import com.campusconnect.userservice.audit.model.AuditAction;
import com.campusconnect.userservice.audit.model.AuditTargetType;
import com.campusconnect.userservice.audit.service.AuditLog;
import com.campusconnect.userservice.auth.model.SignInResult;
import com.campusconnect.userservice.auth.service.AuthService;
import com.campusconnect.userservice.auth.service.LoginAttemptLimiter;
import com.campusconnect.userservice.auth.service.RefreshTokenService;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.util.Hashing;
import com.campusconnect.userservice.password.config.PasswordResetProperties;
import com.campusconnect.userservice.password.dto.ChangePasswordRequest;
import com.campusconnect.userservice.password.dto.CompleteResetRequest;
import com.campusconnect.userservice.password.dto.PasswordResetRequest;
import com.campusconnect.userservice.password.dto.ResetCodeSent;
import com.campusconnect.userservice.password.dto.ResetSession;
import com.campusconnect.userservice.password.dto.VerifyResetCodeRequest;
import com.campusconnect.userservice.password.repository.ResetSessionStore;
import com.campusconnect.userservice.user.model.User;
import com.campusconnect.userservice.user.repository.UserRepository;
import com.campusconnect.userservice.user.service.CurrentUserService;
import com.campusconnect.userservice.verification.config.OneTimeCodeProperties;
import com.campusconnect.userservice.verification.model.Purpose;
import com.campusconnect.userservice.verification.model.VerificationResult;
import com.campusconnect.userservice.verification.service.OneTimeCodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PasswordService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final OneTimeCodeService codes;
    private final OneTimeCodeProperties codeProperties;
    private final ResetSessionStore resetSessions;
    private final PasswordResetProperties resetProperties;
    private final RefreshTokenService refreshTokens;
    private final LoginAttemptLimiter loginAttempts;
    private final CurrentUserService currentUser;
    private final AuthService authService;
    private final AuditLog auditLog;

    public ResetCodeSent requestReset(PasswordResetRequest request) {
        String email = request.email();
        User user = users.findByEmailAndDeletedFalse(email).orElse(null);
        if (user != null && user.isActive()) {
            codes.issue(Purpose.PASSWORD_RESET, subjectIdFor(email), email);
        } else {
            codes.checkAndRecordSend(Purpose.PASSWORD_RESET, subjectIdFor(email), email);
        }
        return new ResetCodeSent(email, codeProperties.codeTtl().toSeconds(), codeProperties.resendCooldown().toSeconds());
    }

    public ResetSession verifyCode(VerifyResetCodeRequest request) {
        VerificationResult result = codes.verify(Purpose.PASSWORD_RESET, subjectIdFor(request.email()), request.code());
        if (!result.verified()) {
            throw new BusinessException(ErrorCode.VERIFICATION_FAILED);
        }
        User user = users.findByEmailAndDeletedFalse(request.email()).orElse(null);
        if (user == null || !user.isActive()) {
            throw new BusinessException(ErrorCode.VERIFICATION_FAILED);
        }
        String resetToken = resetSessions.create(user.getId(), resetProperties.sessionTtl());
        return new ResetSession(resetToken, resetProperties.sessionTtl().toSeconds());
    }

    public void completeReset(CompleteResetRequest request) {
        String userId = resetSessions.consume(request.resetToken());
        if (userId == null) {
            throw new BusinessException(ErrorCode.RESET_SESSION_EXPIRED);
        }
        User user = users.findByIdAndDeletedFalse(userId).orElse(null);
        if (user == null || !user.isActive()) {
            throw new BusinessException(ErrorCode.RESET_SESSION_EXPIRED);
        }

        users.setPasswordHash(userId, passwordEncoder.encode(request.newPassword()));
        refreshTokens.endAllSessions(userId);
        loginAttempts.clearAttempts(user.getEmail());
        auditLog.record(userId, AuditAction.PASSWORD_RESET, AuditTargetType.USER, userId);
    }

    public SignInResult changePassword(ChangePasswordRequest request) {
        User user = currentUser.getCurrentUser();

        loginAttempts.recordAttempt(user.getEmail());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CURRENT_PASSWORD);
        }
        loginAttempts.clearAttempts(user.getEmail());
        if (request.newPassword().equals(request.currentPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_UNCHANGED);
        }

        users.setPasswordHash(user.getId(), passwordEncoder.encode(request.newPassword()));
        refreshTokens.endAllSessions(user.getId());
        auditLog.record(user.getId(), AuditAction.PASSWORD_CHANGED, AuditTargetType.USER, user.getId());
        return authService.startNewSession(user);
    }

    private static String subjectIdFor(String email) {
        return Hashing.sha256Hex(email);
    }
}
