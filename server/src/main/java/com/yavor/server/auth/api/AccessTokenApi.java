package com.yavor.server.auth.api;

import java.util.Optional;

public interface AccessTokenApi {

    Optional<AccessTokenIdentity> authenticate(String accessToken);
    boolean isActive(AccessTokenIdentity identity);
}
