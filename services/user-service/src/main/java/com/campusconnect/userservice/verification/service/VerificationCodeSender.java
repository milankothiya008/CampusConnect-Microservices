package com.campusconnect.userservice.verification.service;

import com.campusconnect.userservice.verification.model.Purpose;
import java.time.Duration;

public interface VerificationCodeSender {

    void sendCode(String email, Purpose purpose, String code, Duration validFor);
}
