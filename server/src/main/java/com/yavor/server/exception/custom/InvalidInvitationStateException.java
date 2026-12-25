package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class InvalidInvitationStateException extends ApiException {

    public InvalidInvitationStateException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
