package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class InvalidSessionException extends ApiException {

    public InvalidSessionException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}
