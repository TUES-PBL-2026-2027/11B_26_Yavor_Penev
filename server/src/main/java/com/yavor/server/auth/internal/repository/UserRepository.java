package com.yavor.server.auth.internal.repository;

import com.yavor.server.auth.api.SystemRole;
import com.yavor.server.auth.internal.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
    boolean existsByIdAndSystemRoleAndActiveTrueAndEmailVerifiedAtIsNotNull(UUID id, SystemRole systemRole);
    long countByActiveTrue();
    long countByActiveFalse();
    long countByEmailVerifiedAtIsNotNull();
    long countBySystemRole(SystemRole systemRole);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.email = :email")
    Optional<User> findByEmailForUpdate(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :userId")
    Optional<User> findByIdForUpdate(@Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id IN :userIds ORDER BY u.id")
    List<User> findAllByIdForUpdate(@Param("userIds") Collection<UUID> userIds);
}
