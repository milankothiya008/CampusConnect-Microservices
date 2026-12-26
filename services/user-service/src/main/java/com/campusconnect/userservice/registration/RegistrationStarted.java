package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.registration.dto.RegistrationAccepted;

/**
 * What {@link RegistrationService} hands to the controller after step 1 or a resend.
 *
 * @param registrationId goes into the registration cookie
 * @param response       the JSON body
 */
public record RegistrationStarted(String registrationId, RegistrationAccepted response) {
}
