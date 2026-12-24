package com.campusconnect.userservice.user;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Put on a DTO field: the value must be something {@link PhoneNumber#of} accepts.
 *
 * <p>Reuses the value object's own rule, so "what is a valid phone number" is defined exactly once.
 * An invalid number is reported like any other invalid field ({@code VALIDATION_FAILED}, with a message
 * for the {@code phone} field). {@code null} counts as valid: add {@code @NotBlank} when the field is required.
 */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidPhoneNumber.Validator.class)
public @interface ValidPhoneNumber {

    String message() default "Enter a valid 10-digit Indian mobile number";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidPhoneNumber, String> {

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
}
