package com.campusconnect.userservice.university.email;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Faculty addresses: {@code <first name>.<department>}, e.g. {@code mrudang.ce}. */
@Component
public class FacultyEmailRule implements UniversityEmailRule {

    private static final Pattern FORMAT = Pattern.compile("^([a-z]+)\\.([a-z]{2,4})$");

    @Override
    public Optional<UniversityIdentity> match(String localPart) {
        Matcher matcher = FORMAT.matcher(localPart);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(UniversityIdentity.faculty(matcher.group(2).toUpperCase(Locale.ROOT)));
    }
}
