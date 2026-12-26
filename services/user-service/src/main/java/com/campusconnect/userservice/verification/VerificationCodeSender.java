package com.campusconnect.userservice.verification;

import java.time.Duration;

public interface VerificationCodeSender {

    void sendCode(String email, Purpose purpose, String code, Duration validFor);
}
