package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class InvalidMediaTypeException extends ApiException {

    public InvalidMediaTypeException(String message) {
        super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, message);
    }
}
