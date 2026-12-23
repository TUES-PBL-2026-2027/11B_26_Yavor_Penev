package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class VerificationResendTooSoonException extends ApiException {

    public VerificationResendTooSoonException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
