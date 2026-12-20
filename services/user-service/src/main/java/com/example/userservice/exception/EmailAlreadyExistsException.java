package com.example.userservice.exception;

import org.springframework.http.HttpStatus;

public class EmailAlreadyExistsException extends AppException {

    public EmailAlreadyExistsException(String message) {
        super(message, HttpStatus.ALREADY_REPORTED);
    }
}