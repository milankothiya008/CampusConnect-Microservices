package com.campusconnect.userservice.registration.service;

public interface ExistingAccountNotifier {

    void notifyRegistrationAttempt(String email);
}
