package com.campusconnect.userservice.registration.service;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.registration.dto.AccountType;
import com.campusconnect.userservice.registration.dto.RegisterRequest;
import com.campusconnect.userservice.registration.dto.RegistrationAccepted;
import com.campusconnect.userservice.registration.dto.ResendVerificationRequest;
import com.campusconnect.userservice.registration.dto.VerifyEmailRequest;
import com.campusconnect.userservice.registration.model.PendingRegistration;
import com.campusconnect.userservice.registration.model.RegistrationStarted;
import com.campusconnect.userservice.registration.repository.PendingRegistrationStore;
import com.campusconnect.userservice.university.model.UniversityIdentity;
import com.campusconnect.userservice.university.service.DepartmentBatchChecker;
import com.campusconnect.userservice.university.service.UniversityEmailPolicy;
import com.campusconnect.userservice.user.dto.UserResponse;
import com.campusconnect.userservice.user.mapper.UserMapper;
import com.campusconnect.userservice.user.model.PhoneNumber;
import com.campusconnect.userservice.user.model.Theme;
import com.campusconnect.userservice.user.model.User;
import com.campusconnect.userservice.user.repository.UserRepository;
import com.campusconnect.userservice.verification.config.OneTimeCodeProperties;
import com.campusconnect.userservice.verification.model.Purpose;
import com.campusconnect.userservice.verification.model.VerificationOutcome;
import com.campusconnect.userservice.verification.model.VerificationResult;
import com.campusconnect.userservice.verification.service.OneTimeCodeService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final UniversityEmailPolicy emailPolicy;
    private final DepartmentBatchChecker departmentBatchChecker;
    private final UserRepository users;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final PendingRegistrationStore pendingRegistrations;
    private final OneTimeCodeService codes;
    private final OneTimeCodeProperties codeProperties;
    private final ExistingAccountNotifier existingAccountNotifier;

    public RegistrationStarted register(RegisterRequest request) {
        UniversityIdentity identity = identifyByEmail(request.email(), request.accountType());
        departmentBatchChecker.requireActive(identity);

        String passwordHash = passwordEncoder.encode(request.password());
        String registrationId = UUID.randomUUID().toString();

        if (users.existsByEmail(request.email())) {
            codes.checkAndRecordSend(Purpose.REGISTRATION, registrationId, request.email());
            existingAccountNotifier.notifyRegistrationAttempt(request.email());
            return registrationStarted(registrationId, request.email());
        }

        PhoneNumber phone = PhoneNumber.of(request.phone());
        if (users.existsByPhone(phone.value())) {
            throw new BusinessException(ErrorCode.PHONE_ALREADY_IN_USE);
        }

        pendingRegistrations.save(new PendingRegistration(
                registrationId, request.email(), identity, request.name(), passwordHash, phone.value()));
        codes.issue(Purpose.REGISTRATION, registrationId, request.email());
        return registrationStarted(registrationId, request.email());
    }

    public UserResponse verify(String registrationId, VerifyEmailRequest request) {
        PendingRegistration pending = findPendingRegistration(registrationId, request.email());
        if (pending == null) {
            throw new BusinessException(ErrorCode.VERIFICATION_FAILED,
                    "We could not find your registration. It ends after 30 minutes and works only in the browser that started it. Please register again.");
        }

        VerificationResult result = codes.verify(Purpose.REGISTRATION, pending.id(), request.code());
        if (!result.verified()) {
            throw verificationError(result);
        }

        User user = createUser(pending);
        pendingRegistrations.delete(pending.id());
        return userMapper.toResponse(user);
    }

    public RegistrationAccepted resend(String registrationId, ResendVerificationRequest request) {
        PendingRegistration pending = findPendingRegistration(registrationId, request.email());
        if (pending != null) {
            codes.issue(Purpose.REGISTRATION, pending.id(), request.email());
        } else if (registrationId != null) {
            codes.checkAndRecordSend(Purpose.REGISTRATION, registrationId, request.email());
        }
        return acceptedResponse(request.email());
    }

    private PendingRegistration findPendingRegistration(String registrationId, String email) {
        PendingRegistration pending = pendingRegistrations.find(registrationId);
        if (pending == null || !pending.email().equals(email)) {
            return null;
        }
        return pending;
    }

    private UniversityIdentity identifyByEmail(String email, AccountType accountType) {
        UniversityIdentity identity = emailPolicy.identify(email).orElse(null);
        if (identity == null || identity.role() != accountType.role()) {
            throw wrongEmailFormatError(accountType);
        }
        return identity;
    }

    private BusinessException wrongEmailFormatError(AccountType accountType) {
        String domain = emailPolicy.emailDomain();
        return switch (accountType) {
            case STUDENT -> new BusinessException(ErrorCode.EMAIL_NOT_STUDENT_FORMAT,
                    "Use your student email, for example 24ceuog001@" + domain + ".");
            case FACULTY -> new BusinessException(ErrorCode.EMAIL_NOT_FACULTY_FORMAT,
                    "Use your faculty email, for example firstname.ce@" + domain + ".");
        };
    }

    private BusinessException verificationError(VerificationResult result) {
        if (result.outcome() == VerificationOutcome.WRONG_CODE && result.attemptsLeft() > 0) {
            return new BusinessException(ErrorCode.VERIFICATION_FAILED,
                    "Wrong code. " + result.attemptsLeft() + " attempts left.",
                    Map.of("attemptsLeft", result.attemptsLeft()));
        }
        return new BusinessException(ErrorCode.VERIFICATION_FAILED,
                "This code no longer works. Please request a new code.",
                Map.of("attemptsLeft", 0));
    }

    private User createUser(PendingRegistration pending) {
        User user = new User();
        user.setEmail(pending.email());
        user.setName(pending.name());
        user.setPasswordHash(pending.passwordHash());
        user.setPhone(pending.phone());
        user.setRole(pending.identity().role());
        user.setDepartmentCode(pending.identity().departmentCode());
        user.setBatchCode(pending.identity().batchCode());
        user.setActive(true);
        user.setEmailPreference(true);
        user.setEmailVerifiedAt(Instant.now());
        user.setTheme(Theme.SYSTEM);
        try {
            return users.insert(user);
        } catch (DuplicateKeyException e) {
            pendingRegistrations.delete(pending.id());
            boolean phoneTaken = String.valueOf(e.getMessage()).contains("phone");
            throw new BusinessException(phoneTaken ? ErrorCode.PHONE_ALREADY_IN_USE : ErrorCode.ACCOUNT_ALREADY_EXISTS);
        }
    }

    private RegistrationStarted registrationStarted(String registrationId, String email) {
        return new RegistrationStarted(registrationId, acceptedResponse(email));
    }

    private RegistrationAccepted acceptedResponse(String email) {
        return new RegistrationAccepted(email,
                codeProperties.codeTtl().toSeconds(), codeProperties.resendCooldown().toSeconds());
    }
}
