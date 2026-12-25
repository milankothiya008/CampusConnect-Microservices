package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.registration.dto.AccountType;
import com.campusconnect.userservice.registration.dto.RegisterRequest;
import com.campusconnect.userservice.registration.dto.RegistrationAccepted;
import com.campusconnect.userservice.registration.dto.ResendVerificationRequest;
import com.campusconnect.userservice.registration.dto.VerifyEmailRequest;
import com.campusconnect.userservice.university.ReferenceDataService;
import com.campusconnect.userservice.university.email.UniversityEmailPolicy;
import com.campusconnect.userservice.university.email.UniversityIdentity;
import com.campusconnect.userservice.user.PhoneNumber;
import com.campusconnect.userservice.user.User;
import com.campusconnect.userservice.user.UserMapper;
import com.campusconnect.userservice.user.UserRepository;
import com.campusconnect.userservice.user.dto.UserResponse;
import com.campusconnect.userservice.verification.OneTimeCodeProperties;
import com.campusconnect.userservice.verification.OneTimeCodeService;
import com.campusconnect.userservice.verification.Purpose;
import com.campusconnect.userservice.verification.VerificationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/**
 * Sign-up in two steps: {@link #register} accepts the details and emails a code; {@link #verify}
 * checks the code and only then creates the account (F01 decisions D7 and D8).
 *
 * <p>This class only orchestrates. Each rule lives in its own class: email formats in
 * {@link UniversityEmailPolicy}, codes in {@link OneTimeCodeService}, storage in
 * {@link PendingRegistrationStore}, sending email behind {@link ExistingAccountNotifier}.
 */
@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final UniversityEmailPolicy emailPolicy;
    private final ReferenceDataService referenceData;
    private final UserRepository users;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final PendingRegistrationStore pendingRegistrations;
    private final OneTimeCodeService codes;
    private final OneTimeCodeProperties codeProperties;
    private final ExistingAccountNotifier existingAccountNotifier;

    /** What the controller needs: the id for the cookie, and the response body. */
    public record Started(String registrationId, RegistrationAccepted response) {
    }

    /** Step 1. Nothing is written to MongoDB here. */
    public Started register(RegisterRequest request) {
        UniversityIdentity identity = identify(request.email(), request.accountType());
        referenceData.requireActive(identity);

        // Hash before looking the email up, so both branches below take about the same time:
        // a fast answer must not reveal "this email already has an account".
        String passwordHash = passwordEncoder.encode(request.password());
        String registrationId = UUID.randomUUID().toString();

        if (users.existsByEmail(request.email())) {
            // Same rate limits and same answer as a real sign-up, but no code: the real owner gets a
            // notice instead, and the cookie we hand out matches nothing in Redis (decision D7).
            codes.reserveSend(Purpose.REGISTRATION, registrationId, request.email());
            existingAccountNotifier.notifyRegistrationAttempt(request.email());
            return started(registrationId, request.email());
        }

        PhoneNumber phone = PhoneNumber.of(request.phone());
        if (users.existsByPhone(phone.value())) {
            throw new BusinessException(ErrorCode.PHONE_ALREADY_IN_USE);
        }

        pendingRegistrations.save(new PendingRegistration(
                registrationId, request.email(), identity, request.name(), passwordHash, phone.value()));
        codes.issue(Purpose.REGISTRATION, registrationId, request.email());
        return started(registrationId, request.email());
    }

    /**
     * Step 2. Safe to retry at any point: the code works only once, the pending entry is deleted only
     * after the user exists, and the unique indexes stop any duplicate (decision D8).
     *
     * @param registrationId from the {@code cc_reg} cookie; {@code null} if there was none
     */
    public UserResponse verify(String registrationId, VerifyEmailRequest request) {
        PendingRegistration pending = findPending(registrationId, request.email());
        if (pending == null) {
            throw new BusinessException(ErrorCode.VERIFICATION_FAILED,
                    "This code has expired. Please register again or request a new code.");
        }

        VerificationResult result = codes.verify(Purpose.REGISTRATION, pending.id(), request.code());
        if (!result.verified()) {
            throw verificationFailed(result);
        }

        User user = createUser(pending);
        pendingRegistrations.delete(pending.id());
        return userMapper.toResponse(user);
    }

    /**
     * Sends a new code. Gives the same answer whether or not a matching registration exists, and applies
     * the same rate limits, so it can't be used to find out who has registered.
     */
    public RegistrationAccepted resend(String registrationId, ResendVerificationRequest request) {
        PendingRegistration pending = findPending(registrationId, request.email());
        if (pending != null) {
            codes.issue(Purpose.REGISTRATION, pending.id(), request.email());
        } else if (registrationId != null) {
            codes.reserveSend(Purpose.REGISTRATION, registrationId, request.email());
        }
        return accepted(request.email());
    }

    /** The pending registration of this cookie, but only if it is for this email; otherwise {@code null}. */
    private PendingRegistration findPending(String registrationId, String email) {
        PendingRegistration pending = pendingRegistrations.find(registrationId);
        if (pending == null || !pending.email().equals(email)) {
            return null;
        }
        return pending;
    }

    private UniversityIdentity identify(String email, AccountType accountType) {
        UniversityIdentity identity = emailPolicy.identify(email).orElse(null);
        if (identity == null || identity.role() != accountType.role()) {
            throw wrongEmailFormat(accountType);
        }
        return identity;
    }

    private BusinessException wrongEmailFormat(AccountType accountType) {
        String domain = emailPolicy.emailDomain();
        return switch (accountType) {
            case STUDENT -> new BusinessException(ErrorCode.EMAIL_NOT_STUDENT_FORMAT,
                    "Use your student email, for example 24ceuog001@" + domain + ".");
            case FACULTY -> new BusinessException(ErrorCode.EMAIL_NOT_FACULTY_FORMAT,
                    "Use your faculty email, for example firstname.ce@" + domain + ".");
        };
    }

    private BusinessException verificationFailed(VerificationResult result) {
        if (result.outcome() == VerificationResult.Outcome.WRONG_CODE && result.attemptsLeft() > 0) {
            return new BusinessException(ErrorCode.VERIFICATION_FAILED,
                    "Wrong code. " + result.attemptsLeft() + " attempts left.",
                    Map.of("attemptsLeft", result.attemptsLeft()));
        }
        return new BusinessException(ErrorCode.VERIFICATION_FAILED,
                "This code no longer works. Please request a new code.",
                Map.of("attemptsLeft", 0));
    }

    private User createUser(PendingRegistration pending) {
        User user = User.register(pending.email(), pending.identity(), pending.name(),
                pending.passwordHash(), new PhoneNumber(pending.phone()));
        try {
            return users.insert(user);
        } catch (DuplicateKeyException e) {
            // The unique index caught a duplicate that slipped past the earlier checks, e.g. the same
            // person verified two sign-ups, or someone else took this phone number in the meantime.
            pendingRegistrations.delete(pending.id());
            boolean phoneTaken = String.valueOf(e.getMessage()).contains("phone");
            throw new BusinessException(phoneTaken ? ErrorCode.PHONE_ALREADY_IN_USE : ErrorCode.ACCOUNT_ALREADY_EXISTS);
        }
    }

    private Started started(String registrationId, String email) {
        return new Started(registrationId, accepted(email));
    }

    private RegistrationAccepted accepted(String email) {
        return new RegistrationAccepted(email,
                codeProperties.codeTtl().toSeconds(), codeProperties.resendCooldown().toSeconds());
    }
}
