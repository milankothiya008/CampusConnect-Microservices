package com.campusconnect.userservice.verification;

public record VerificationResult(VerificationOutcome outcome, int attemptsLeft) {

    public boolean verified() {
        return outcome == VerificationOutcome.VERIFIED;
    }
}
