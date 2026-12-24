package com.campusconnect.userservice.registration;

/**
 * Tells the owner of an existing account that someone tried to register with their email (a "port",
 * like {@code VerificationCodeSender}).
 *
 * <p>This is what lets registration answer "check your email" for every address, existing or not,
 * without leaving the real owner in the dark (F01 decision D7).
 */
public interface ExistingAccountNotifier {

    void notifyRegistrationAttempt(String email);
}
