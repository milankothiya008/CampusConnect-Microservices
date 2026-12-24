package com.campusconnect.userservice.common.error;

import org.springframework.http.HttpStatus;

public class EmailAlreadyExistsException extends AppException {

    public EmailAlreadyExistsException(String message) {
        super(message, HttpStatus.ALREADY_REPORTED);
    }
}
