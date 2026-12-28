package com.yavor.server.exception.custom;

import org.springframework.http.HttpStatus;

public class InvitationExpiredException extends ApiException {

    public InvitationExpiredException(String message) {
        super(HttpStatus.GONE, message);
    }
}
