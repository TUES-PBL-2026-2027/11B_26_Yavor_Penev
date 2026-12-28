package com.yavor.server.auth.api;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuthApi {

    Optional<UserSummary> findUserById(UUID userId);
    Optional<UserSummary> findUserByEmail(String email);
    List<UserSummary> findUsersByIds(Collection<UUID> userIds);
    ProfilePicture getProfilePicture(UUID userId);
}
