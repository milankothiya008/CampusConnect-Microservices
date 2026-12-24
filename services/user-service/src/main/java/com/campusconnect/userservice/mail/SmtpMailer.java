package com.campusconnect.userservice.mail;

import com.campusconnect.userservice.common.config.AsyncConfig;
import com.campusconnect.userservice.registration.ExistingAccountNotifier;
import com.campusconnect.userservice.verification.Purpose;
import com.campusconnect.userservice.verification.VerificationCodeSender;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * The SMTP "adapter" behind the business code's ports (F01 decision D10). It is the only class that
 * knows email is sent over SMTP.
 *
 * <p>{@code @Async}: each method returns immediately and the email is sent on the mail thread pool
 * ({@link AsyncConfig}), so a slow or failing mail server never slows down or breaks a request.
 * A failure is logged; the user can ask for a new code.
 *
 * <p>Package-private on purpose: no class outside {@code mail} can depend on it directly.
 */
@Slf4j
@Component
class SmtpMailer implements VerificationCodeSender, ExistingAccountNotifier {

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
        message.setFrom(from); // without a From header, mail filters treat the message as spam
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            mailSender.send(message);
            log.info("Email sent: {}", subject); // never log the recipient's code
        } catch (MailException e) {
            log.error("Email could not be sent: {}", subject, e);
        }
    }
}
