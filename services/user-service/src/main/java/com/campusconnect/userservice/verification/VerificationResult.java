package com.campusconnect.userservice.verification;

/** The answer to "is this code right?". */
public record VerificationResult(VerificationOutcome outcome, int attemptsLeft) {

    public boolean verified() {
        return outcome == VerificationOutcome.VERIFIED;
    }
}
