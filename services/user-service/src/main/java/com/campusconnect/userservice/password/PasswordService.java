package com.campusconnect.userservice.password;

import com.campusconnect.userservice.audit.AuditAction;
import com.campusconnect.userservice.audit.AuditLog;
import com.campusconnect.userservice.audit.AuditTargetType;
import com.campusconnect.userservice.auth.AuthService;
import com.campusconnect.userservice.auth.LoginAttemptLimiter;
import com.campusconnect.userservice.auth.SignInResult;
import com.campusconnect.userservice.auth.refreshtoken.RefreshTokenService;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.text.Hashing;
import com.campusconnect.userservice.password.dto.ChangePasswordRequest;
import com.campusconnect.userservice.password.dto.CompleteResetRequest;
import com.campusconnect.userservice.password.dto.PasswordResetRequest;
import com.campusconnect.userservice.password.dto.ResetCodeSent;
import com.campusconnect.userservice.password.dto.ResetSession;
import com.campusconnect.userservice.password.dto.VerifyResetCodeRequest;
import com.campusconnect.userservice.user.CurrentUserService;
import com.campusconnect.userservice.user.User;
import com.campusconnect.userservice.user.UserRepository;
import com.campusconnect.userservice.verification.OneTimeCodeProperties;
import com.campusconnect.userservice.verification.OneTimeCodeService;
import com.campusconnect.userservice.verification.Purpose;
import com.campusconnect.userservice.verification.VerificationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Forgot password (SRS R1.6) and change password (R1.7).
 *
 * <p>Reset, in three steps: email → 6-digit code → reset session (15 min) → new password.
 * No step reveals whether an account exists for the email (S10, F03 D1).
 */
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

    // --- Forgot password --------------------------------------------------------------------------

    /** Step 1: email a code. Same answer and same limits whether or not the account exists. */
    public ResetCodeSent requestReset(PasswordResetRequest request) {
        String email = request.email();
        User user = users.findByEmailAndDeletedFalse(email).orElse(null);
        if (user != null && user.isActive()) {
            codes.issue(Purpose.PASSWORD_RESET, subjectOf(email), email);
        } else {
            codes.reserveSend(Purpose.PASSWORD_RESET, subjectOf(email), email); // limits only, nothing sent
        }
        return new ResetCodeSent(email, codeProperties.codeTtl().toSeconds(), codeProperties.resendCooldown().toSeconds());
    }

    /**
     * Step 2: a correct code becomes a reset session.
     * One answer for every failure (wrong, expired, too many attempts, no account): it reveals nothing.
     */
    public ResetSession verifyCode(VerifyResetCodeRequest request) {
        VerificationResult result = codes.verify(Purpose.PASSWORD_RESET, subjectOf(request.email()), request.code());
        if (!result.verified()) {
            throw new BusinessException(ErrorCode.VERIFICATION_FAILED);
        }
        User user = users.findByEmailAndDeletedFalse(request.email()).orElse(null);
        if (user == null || !user.isActive()) { // deactivated after the code was sent
            throw new BusinessException(ErrorCode.VERIFICATION_FAILED);
        }
        String resetToken = resetSessions.start(user.getId(), resetProperties.sessionTtl());
        return new ResetSession(resetToken, resetProperties.sessionTtl().toSeconds());
    }

    /** Step 3: set the new password. Every session ends: whoever knew the old password is signed out. */
    public void completeReset(CompleteResetRequest request) {
        String userId = resetSessions.finish(request.resetToken()); // works once (F03 D2)
        if (userId == null) {
            throw new BusinessException(ErrorCode.RESET_SESSION_EXPIRED);
        }
        User user = users.findByIdAndDeletedFalse(userId).orElse(null);
        if (user == null || !user.isActive()) {
            throw new BusinessException(ErrorCode.RESET_SESSION_EXPIRED);
        }

        users.setPasswordHash(userId, passwordEncoder.encode(request.newPassword()));
        refreshTokens.endAllSessions(userId);
        loginAttempts.reset(user.getEmail()); // a lock-out caused by someone's guessing ends too
        auditLog.record(userId, AuditAction.PASSWORD_RESET, AuditTargetType.USER, userId);
    }

    // --- Change password (signed in) --------------------------------------------------------------

    /**
     * Checks the current password, saves the new one, signs out every other device, and returns a new
     * session for this device, so the user stays signed in here (F03 D4).
     */
    public SignInResult changePassword(ChangePasswordRequest request) {
        User user = currentUser.getCurrentUser();

        // Someone with a stolen access token could guess the current password: count it like a login.
        loginAttempts.recordAttempt(user.getEmail());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CURRENT_PASSWORD);
        }
        loginAttempts.reset(user.getEmail());
        if (request.newPassword().equals(request.currentPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_UNCHANGED);
        }

        users.setPasswordHash(user.getId(), passwordEncoder.encode(request.newPassword()));
        refreshTokens.endAllSessions(user.getId());
        auditLog.record(user.getId(), AuditAction.PASSWORD_CHANGED, AuditTargetType.USER, user.getId());
        return authService.startNewSession(user);
    }

    /**
     * The code's "subject" is the hashed email, not the user id: it exists for every email, so an address
     * without an account gets exactly the same keys, limits and answers (F03 D1).
     */
    private static String subjectOf(String email) {
        return Hashing.sha256Hex(email);
    }
}
