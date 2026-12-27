package com.campusconnect.userservice.verification.model;

public record VerificationResult(VerificationOutcome outcome, int attemptsLeft) {

    public boolean verified() {
        return outcome == VerificationOutcome.VERIFIED;
    }
}
