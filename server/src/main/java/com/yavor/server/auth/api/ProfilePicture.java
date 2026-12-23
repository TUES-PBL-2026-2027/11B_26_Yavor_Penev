package com.yavor.server.auth.api;

public record ProfilePicture(
        byte[] content,
        String contentType
) {
}
