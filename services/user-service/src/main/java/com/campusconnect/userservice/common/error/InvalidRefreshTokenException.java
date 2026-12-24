package com.campusconnect.userservice.common.error;

import org.springframework.http.HttpStatus;

public class InvalidRefreshTokenException extends AppException {
    public InvalidRefreshTokenException(String message) {
        super(message, HttpStatus.NOT_FOUND);
    }
}
