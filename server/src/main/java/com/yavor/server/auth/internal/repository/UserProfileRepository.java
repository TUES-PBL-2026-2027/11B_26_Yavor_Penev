package com.yavor.server.auth.internal.repository;

import com.yavor.server.auth.internal.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {
}
