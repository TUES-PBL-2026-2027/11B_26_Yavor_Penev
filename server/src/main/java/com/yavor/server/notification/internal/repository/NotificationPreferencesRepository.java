package com.yavor.server.notification.internal.repository;

import com.yavor.server.notification.internal.entity.NotificationPreferences;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface NotificationPreferencesRepository extends JpaRepository<NotificationPreferences, UUID> {

    @Modifying
    @Query(value = """
            INSERT INTO notification_preferences (user_id)
            VALUES (:userId)
            ON CONFLICT (user_id) DO NOTHING
            """, nativeQuery = true)
    void initializeForUser(@Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM NotificationPreferences p WHERE p.userId = :userId")
    Optional<NotificationPreferences> findByIdForUpdate(@Param("userId") UUID userId);
}
