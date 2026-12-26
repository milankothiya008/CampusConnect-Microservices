package com.campusconnect.userservice.registration;

public interface ExistingAccountNotifier {

    void notifyRegistrationAttempt(String email);
}
