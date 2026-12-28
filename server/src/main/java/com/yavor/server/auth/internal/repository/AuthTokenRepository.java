package com.yavor.server.auth.internal.repository;

import com.yavor.server.auth.internal.entity.AuthToken;
import com.yavor.server.auth.internal.entity.AuthTokenPurpose;
import com.yavor.server.auth.internal.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AuthTokenRepository extends JpaRepository<AuthToken, UUID> {

    Optional<AuthToken> findTopByUserAndPurposeOrderByCreatedAtDesc(User user, AuthTokenPurpose purpose);
}
