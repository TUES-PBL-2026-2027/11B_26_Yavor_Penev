package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class AccountLockedException extends ApiException {

    public AccountLockedException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
