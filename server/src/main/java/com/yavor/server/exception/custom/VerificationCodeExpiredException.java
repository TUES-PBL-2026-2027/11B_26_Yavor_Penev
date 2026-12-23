package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class VerificationCodeExpiredException extends ApiException {

    public VerificationCodeExpiredException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
