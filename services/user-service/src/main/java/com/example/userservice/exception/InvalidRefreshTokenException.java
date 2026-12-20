package com.example.userservice.exception;

import org.springframework.http.HttpStatus;

public class InvalidRefreshTokenException extends AppException {
    public InvalidRefreshTokenException(String message) {
        super(message, HttpStatus.NOT_FOUND);
    }
}