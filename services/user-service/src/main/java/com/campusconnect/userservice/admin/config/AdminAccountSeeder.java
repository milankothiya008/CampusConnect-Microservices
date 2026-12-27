package com.campusconnect.userservice.admin.config;

import com.campusconnect.userservice.audit.model.AuditAction;
import com.campusconnect.userservice.audit.model.AuditTargetType;
import com.campusconnect.userservice.audit.service.AuditLog;
import com.campusconnect.userservice.common.util.Emails;
import com.campusconnect.userservice.university.config.UniversityProperties;
import com.campusconnect.userservice.user.model.Role;
import com.campusconnect.userservice.user.model.Theme;
import com.campusconnect.userservice.user.model.User;
import com.campusconnect.userservice.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AdminAccountSeeder implements ApplicationRunner {

    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_PASSWORD_LENGTH = 72;

    private final UserRepository users;
    private final UniversityProperties university;
    private final AdminProperties admin;
    private final PasswordEncoder passwordEncoder;
    private final AuditLog auditLog;

    @Override
    public void run(ApplicationArguments args) {
        String email = Emails.normalize(university.adminEmail());
        if (users.existsByEmail(email)) {
            return;
        }

        String password = admin.initialPassword();
        if (password == null || password.isBlank()) {
            log.warn("No admin account yet. Set ADMIN_INITIAL_PASSWORD and restart to create {}", email);
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH || password.length() > MAX_PASSWORD_LENGTH) {
            throw new IllegalStateException("ADMIN_INITIAL_PASSWORD must be "
                    + MIN_PASSWORD_LENGTH + "-" + MAX_PASSWORD_LENGTH + " characters");
        }

        User account = newAdminAccount(email, password);
        try {
            account = users.insert(account);
        } catch (DuplicateKeyException createdByAnotherInstance) {
            return;
        }
        auditLog.record(AuditLog.SYSTEM, AuditAction.ADMIN_ACCOUNT_CREATED, AuditTargetType.USER, account.getId());
        log.info("Admin account {} created. Change its password after the first sign-in.", email);
    }

    private User newAdminAccount(String email, String password) {
        User account = new User();
        account.setEmail(email);
        account.setName(admin.name());
        account.setPasswordHash(passwordEncoder.encode(password));
        account.setRole(Role.ADMIN);
        account.setActive(true);
        account.setEmailPreference(true);
        account.setTheme(Theme.SYSTEM);
        return account;
    }
}
