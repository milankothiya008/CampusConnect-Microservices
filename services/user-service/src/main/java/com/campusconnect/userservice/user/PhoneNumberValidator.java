package com.campusconnect.userservice.user;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** The check behind {@link ValidPhoneNumber}: valid when {@link PhoneNumber#of} accepts the value. */
public class PhoneNumberValidator implements ConstraintValidator<ValidPhoneNumber, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // "required" is @NotBlank's job
        }
        try {
            PhoneNumber.of(value);
            return true;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }
}
