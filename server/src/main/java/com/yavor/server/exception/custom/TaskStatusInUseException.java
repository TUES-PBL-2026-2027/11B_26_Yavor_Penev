package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class TaskStatusInUseException extends ApiException {

    public TaskStatusInUseException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
