package com.campusconnect.userservice.user.model;

import java.util.regex.Pattern;

public record PhoneNumber(String value) {

    private static final Pattern E164_INDIAN_MOBILE = Pattern.compile("^\\+91[6-9]\\d{9}$");

    public PhoneNumber {
        if (value == null || !E164_INDIAN_MOBILE.matcher(value).matches()) {
            throw new IllegalArgumentException("Not a valid Indian mobile number: " + value);
        }
    }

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
