package com.campusconnect.userservice.verification;

/** The answer to "is this code right?". */
public record VerificationResult(Outcome outcome, int attemptsLeft) {

    public enum Outcome {
        VERIFIED,
        WRONG_CODE,
        /** Never issued, expired, already used, or deleted after too many wrong attempts. */
        NO_ACTIVE_CODE
    }

    public boolean verified() {
        return outcome == Outcome.VERIFIED;
    }
}
