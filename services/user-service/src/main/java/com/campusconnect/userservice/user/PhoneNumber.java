package com.campusconnect.userservice.user;

/**
 * An Indian mobile number, always held in E.164 form: {@code +91} followed by 10 digits (F01 decision D5).
 *
 * <p>Because every number is normalised the same way, {@code "98765 43210"} and {@code "+91-9876543210"}
 * are equal, and the unique index on {@code users.phone} really prevents duplicates.
 *
 * <h2>YOUR TURN: Task A (docs/features/F01-user-registration.md, section 9)</h2>
 * <ol>
 *   <li>Write {@code src/test/java/com/campusconnect/userservice/user/PhoneNumberTest.java} first
 *       ({@code @ParameterizedTest} with {@code @CsvSource} for valid input, {@code @ValueSource} for invalid).</li>
 *   <li>Then implement {@link #of}. Until you do, most tests fail: that red build is your to-do list.</li>
 *   <li>Run {@code mvn test}. Everything green means the whole registration flow works with your class.</li>
 * </ol>
 *
 * Rules:
 * <ul>
 *   <li>Accept {@code 9876543210}, {@code 98765 43210}, {@code +91 98765-43210}, {@code 919876543210},
 *       {@code 09876543210}; all give {@code value() = "+919876543210"}.</li>
 *   <li>Reject: not exactly 10 digits after removing the prefix, a first digit outside 6-9, letters, {@code null}.
 *       Reject by throwing {@link IllegalArgumentException}: {@link ValidPhoneNumber} relies on that.</li>
 * </ul>
 *
 * Hints:
 * <ul>
 *   <li>Remove spaces, {@code -}, {@code (} and {@code )} first, then deal with the {@code +91}, {@code 91} or
 *       {@code 0} prefix. Careful: when is a leading {@code 91} a prefix, and when is it part of the number?</li>
 *   <li>A record's canonical constructor is always public, so {@code new PhoneNumber("junk")} is possible.
 *       How can you make an invalid PhoneNumber impossible? (Look up "compact constructor".)</li>
 * </ul>
 */
public record PhoneNumber(String value) {

    /**
     * Parses what a user typed.
     *
     * @return the number in E.164 form, e.g. {@code PhoneNumber[value=+919876543210]}
     * @throws IllegalArgumentException if it is not a valid Indian mobile number
     */
    public static PhoneNumber of(String raw) {
        throw new UnsupportedOperationException("TODO Task A: implement PhoneNumber.of (see the class comment)");
    }

    @Override
    public String toString() {
        return value;
    }
}
