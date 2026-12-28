package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class MediaStorageException extends ApiException {

    public MediaStorageException(String message, Throwable cause) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message, cause);
    }
}
