package com.campusconnect.userservice.verification;

import java.time.Duration;

/**
 * Delivers a one-time code to its owner. This is a "port" (F01 decision D10): the business code depends
 * on this interface only, never on SMTP.
 *
 * <p>Today the implementation is {@code mail.SmtpMailer}. When notification-service exists, a new
 * implementation will publish an event instead, and {@link OneTimeCodeService} won't change at all.
 * Tests plug in a fake that just records the codes.
 */
public interface VerificationCodeSender {

    void sendCode(String email, Purpose purpose, String code, Duration validFor);
}
