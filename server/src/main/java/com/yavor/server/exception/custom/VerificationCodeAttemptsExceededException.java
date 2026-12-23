package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class VerificationCodeAttemptsExceededException extends ApiException {

    public VerificationCodeAttemptsExceededException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
