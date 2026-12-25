package com.campusconnect.userservice.user;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Put on a DTO field: a password we accept. Registration, password reset and password change all use it,
 * so the rule is written once.
 *
 * <p>8 to 72 characters: BCrypt ignores everything after 72 bytes, so a longer password would only look
 * stronger (F01 D15). The two annotations below do the checking; this one just groups them.
 */
@NotBlank(message = "Enter a password")
@Size(min = 8, max = 72, message = "Password must be 8-72 characters")
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = {})
public @interface ValidPassword {

    String message() default "Enter a valid password";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
