package com.yavor.server.chat.internal.websocket;

import com.yavor.server.auth.api.AccessTokenIdentity;

import java.security.Principal;

public record ChatSocketPrincipal(AccessTokenIdentity identity) implements Principal {

    @Override
    public String getName() {
        return identity.userId().toString();
    }
}
