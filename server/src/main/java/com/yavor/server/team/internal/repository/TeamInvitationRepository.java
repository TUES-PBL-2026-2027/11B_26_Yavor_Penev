package com.yavor.server.team.internal.repository;

import com.yavor.server.team.internal.entity.InvitationStatus;
import com.yavor.server.team.internal.entity.TeamInvitation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TeamInvitationRepository extends JpaRepository<TeamInvitation, UUID> {

    @Query("SELECT i FROM TeamInvitation i WHERE i.team.id = :teamId AND LOWER(i.invitedEmail) = :email AND i.status = :status")
    Optional<TeamInvitation> findByTeamIdAndEmailAndStatus(
            @Param("teamId") UUID teamId,
            @Param("email") String email,
            @Param("status") InvitationStatus status
    );

    @Query("SELECT i FROM TeamInvitation i JOIN FETCH i.team WHERE i.team.id = :teamId ORDER BY i.createdAt DESC, i.id")
    List<TeamInvitation> findAllByTeamId(@Param("teamId") UUID teamId);

    @Query("SELECT i FROM TeamInvitation i JOIN FETCH i.team WHERE LOWER(i.invitedEmail) = :email ORDER BY i.createdAt DESC, i.id")
    List<TeamInvitation> findAllByInvitedEmail(@Param("email") String email);

    @Query("SELECT i.team.id FROM TeamInvitation i WHERE i.id = :invitationId")
    Optional<UUID> findTeamIdById(@Param("invitationId") UUID invitationId);

    @Query("SELECT i FROM TeamInvitation i JOIN FETCH i.team WHERE i.tokenHash = :tokenHash")
    Optional<TeamInvitation> findByTokenHash(@Param("tokenHash") String tokenHash);

    @Query("SELECT i FROM TeamInvitation i WHERE i.id = :invitationId AND i.team.id = :teamId")
    Optional<TeamInvitation> findByIdAndTeamId(@Param("invitationId") UUID invitationId, @Param("teamId") UUID teamId);
}
