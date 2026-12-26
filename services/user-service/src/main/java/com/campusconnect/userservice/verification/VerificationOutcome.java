package com.campusconnect.userservice.verification;

/** How a code check ended. */
public enum VerificationOutcome {
    VERIFIED,
    WRONG_CODE,
    /** Never issued, expired, already used, or deleted after too many wrong attempts. */
    NO_ACTIVE_CODE
}
