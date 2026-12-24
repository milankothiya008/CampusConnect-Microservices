package com.campusconnect.userservice.user;

import java.util.regex.Pattern;

/**
 * An Indian mobile number, always held in E.164 form: {@code +91} followed by 10 digits (F01 decision D5).
 *
 * <p>Because every number is normalised the same way, {@code "98765 43210"} and {@code "+91-9876543210"}
 * are equal, and the unique index on {@code users.phone} really prevents duplicates.
 */
public record PhoneNumber(String value) {

    private static final Pattern E164_INDIAN_MOBILE = Pattern.compile("^\\+91[6-9]\\d{9}$");

    /** A record's constructor is always public, so it checks the value too: no invalid PhoneNumber can exist. */
    public PhoneNumber {
        if (value == null || !E164_INDIAN_MOBILE.matcher(value).matches()) {
            throw new IllegalArgumentException("Not a valid Indian mobile number: " + value);
        }
    }

    /**
     * Parses what a user typed, e.g. {@code "98765 43210"}, {@code "+91-98765-43210"} or {@code "09876543210"}.
     *
     * @throws IllegalArgumentException if it is not a valid Indian mobile number
     */
    public static PhoneNumber of(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Phone number is required");
        }
        String digits = raw.replaceAll("[\\s()-]", "");
        if (digits.startsWith("+91")) {
            digits = digits.substring(3);
        } else if (digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        } else if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        return new PhoneNumber("+91" + digits);
    }

    @Override
    public String toString() {
        return value;
    }
}
