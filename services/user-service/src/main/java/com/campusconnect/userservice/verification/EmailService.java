
package com.campusconnect.userservice.verification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    public void sendVerificationOtp(String recipient, String otp) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setTo(recipient);
        message.setSubject("CampusConnect - Verify Your Email");

        message.setText("""
                Welcome to CampusConnect!

                Your email verification OTP is: %s

                This OTP is valid for 5 minutes.

                Do not share this OTP with anyone.

                If you did not request this verification, please ignore this email.

                Regards,
                CampusConnect Team
                """.formatted(otp));

        try {
            mailSender.send(message);

            log.info("Verification email sent successfully");

        } catch (MailException ex) {
            log.error("Failed to send verification email", ex);
            throw new IllegalStateException(
                    "Unable to send verification email. Please try again later."
            );
        }
    }
}
