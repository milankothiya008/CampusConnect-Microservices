package com.campusconnect.userservice.admin;

import com.campusconnect.userservice.audit.AuditAction;
import com.campusconnect.userservice.audit.AuditLog;
import com.campusconnect.userservice.audit.AuditTargetType;
import com.campusconnect.userservice.common.text.Emails;
import com.campusconnect.userservice.university.UniversityProperties;
import com.campusconnect.userservice.user.User;
import com.campusconnect.userservice.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the one admin account on the first start (F04 D1). Nobody can register as admin.
 *
 * <p>Safe to run on every start and on several instances at once: an existing account is never changed
 * (so a restart doesn't reset a password the admin has since changed), and if two instances insert at the
 * same moment, the unique email index lets only one win.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminAccountSeeder implements ApplicationRunner {

    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_PASSWORD_LENGTH = 72; // BCrypt's limit (F01 D15)

    private final UserRepository users;
    private final UniversityProperties university;
    private final AdminProperties admin;
    private final PasswordEncoder passwordEncoder;
    private final AuditLog auditLog;

    @Override
    public void run(ApplicationArguments args) {
        String email = Emails.normalize(university.adminEmail());
        if (users.existsByEmail(email)) {
            return; // created on an earlier start
        }

        String password = admin.initialPassword();
        if (password == null || password.isBlank()) {
            log.warn("No admin account yet. Set ADMIN_INITIAL_PASSWORD and restart to create {}", email);
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH || password.length() > MAX_PASSWORD_LENGTH) {
            // Fail fast: a weak admin password must not reach production.
            throw new IllegalStateException("ADMIN_INITIAL_PASSWORD must be "
                    + MIN_PASSWORD_LENGTH + "-" + MAX_PASSWORD_LENGTH + " characters");
        }

        User account = User.createAdmin(email, admin.name(), passwordEncoder.encode(password));
        try {
            account = users.insert(account);
        } catch (DuplicateKeyException createdByAnotherInstance) {
            return;
        }
        auditLog.record(AuditLog.SYSTEM, AuditAction.ADMIN_ACCOUNT_CREATED, AuditTargetType.USER, account.getId());
        log.info("Admin account {} created. Change its password after the first sign-in.", email);
    }
}
