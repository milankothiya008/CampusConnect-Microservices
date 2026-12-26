package com.campusconnect.userservice.user.validation;

import com.campusconnect.userservice.user.model.PhoneNumber;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PhoneNumberValidator implements ConstraintValidator<ValidPhoneNumber, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        try {
            PhoneNumber.of(value);
            return true;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }
}
