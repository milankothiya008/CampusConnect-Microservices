package com.campusconnect.userservice.university.email;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Student addresses: {@code <batch><department><identity><roll number>}, e.g. {@code 24ceuog001}.
 *
 * <ul>
 *   <li>batch: 2 digits (year of admission)</li>
 *   <li>department: 2 to 4 letters</li>
 *   <li>identity: exactly 3 letters</li>
 *   <li>roll number: exactly 3 digits</li>
 * </ul>
 *
 * The department and the identity are both letters, yet the split is never ambiguous: the identity is
 * always exactly 3 letters, so the department is whatever comes before the last 3 letters
 * ({@code ceuog} gives {@code ce} + {@code uog}).
 */
@Component
public class StudentEmailRule implements UniversityEmailRule {

    private static final Pattern FORMAT = Pattern.compile("^(\\d{2})([a-z]{2,4})([a-z]{3})(\\d{3})$");

    @Override
    public Optional<UniversityIdentity> match(String localPart) {
        Matcher matcher = FORMAT.matcher(localPart);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        String batchCode = matcher.group(1);
        String departmentCode = matcher.group(2).toUpperCase(Locale.ROOT);
        return Optional.of(UniversityIdentity.student(departmentCode, batchCode));
    }
}
