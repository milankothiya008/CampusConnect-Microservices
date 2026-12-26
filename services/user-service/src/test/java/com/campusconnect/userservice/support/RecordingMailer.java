package com.campusconnect.userservice.support;

import com.campusconnect.userservice.registration.service.ExistingAccountNotifier;
import com.campusconnect.userservice.verification.model.Purpose;
import com.campusconnect.userservice.verification.service.VerificationCodeSender;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class RecordingMailer implements VerificationCodeSender, ExistingAccountNotifier {

    private final Map<String, List<String>> codesByEmail = new ConcurrentHashMap<>();
    private final List<String> registrationAttemptNotices = new CopyOnWriteArrayList<>();

    @Override
    public void sendCode(String email, Purpose purpose, String code, Duration validFor) {
        codesByEmail.putIfAbsent(email, new CopyOnWriteArrayList<>());
        codesByEmail.get(email).add(code);
    }

    @Override
    public void notifyRegistrationAttempt(String email) {
        registrationAttemptNotices.add(email);
    }

    public List<String> codesFor(String email) {
        return List.copyOf(codesByEmail.getOrDefault(email, List.of()));
    }

    public String lastCodeFor(String email) {
        List<String> codes = codesFor(email);
        if (codes.isEmpty()) {
            throw new AssertionError("No code was sent to " + email);
        }
        return codes.getLast();
    }

    public List<String> registrationAttemptNotices() {
        return List.copyOf(registrationAttemptNotices);
    }

    public void clear() {
        codesByEmail.clear();
        registrationAttemptNotices.clear();
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {

        @Bean
        @Primary
        RecordingMailer recordingMailer() {
            return new RecordingMailer();
        }
    }
}
