package com.campusconnect.userservice.university.service;

import com.campusconnect.userservice.university.model.UniversityIdentity;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
