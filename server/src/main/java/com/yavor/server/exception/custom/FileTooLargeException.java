package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class FileTooLargeException extends ApiException {

    public FileTooLargeException(String message) {
        super(HttpStatus.valueOf(413), message);
    }
}
