package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class InvalidVerificationCodeException extends ApiException {

    public InvalidVerificationCodeException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
