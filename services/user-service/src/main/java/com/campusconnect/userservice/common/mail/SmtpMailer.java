package com.campusconnect.userservice.common.mail;

import com.campusconnect.userservice.common.config.AsyncConfig;
import com.campusconnect.userservice.registration.service.ExistingAccountNotifier;
import com.campusconnect.userservice.verification.model.Purpose;
import com.campusconnect.userservice.verification.service.VerificationCodeSender;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Slf4j
@Component
public class SmtpMailer implements VerificationCodeSender, ExistingAccountNotifier {

    private final JavaMailSender mailSender;
    private final String from;

    SmtpMailer(JavaMailSender mailSender, @Value("${app.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Async(AsyncConfig.MAIL_EXECUTOR)
    @Override
    public void sendCode(String email, Purpose purpose, String code, Duration validFor) {
        String subject = switch (purpose) {
            case REGISTRATION -> "CampusConnect: verify your email";
            case PASSWORD_RESET -> "CampusConnect: reset your password";
        };
        send(email, subject, """
                Your CampusConnect code is: %s

                It expires in %d minutes. Never share this code with anyone, not even CampusConnect staff.

                If you didn't request it, you can ignore this email.
                """.formatted(code, validFor.toMinutes()));
    }

    @Async(AsyncConfig.MAIL_EXECUTOR)
    @Override
    public void notifyRegistrationAttempt(String email) {
        send(email, "CampusConnect: you already have an account", """
                Someone just tried to create a CampusConnect account with this email address.

                You already have an account. If it was you, sign in, or use "Forgot password" if needed.
                If it wasn't you, you can ignore this email: nothing has changed on your account.
                """);
    }

    private void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            mailSender.send(message);
            log.info("Email sent: {}", subject);
        } catch (MailException e) {
            log.error("Email could not be sent: {}", subject, e);
        }
    }
}
