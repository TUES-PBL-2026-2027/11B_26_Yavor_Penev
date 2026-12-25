package com.yavor.server.team.internal.repository;

import com.yavor.server.team.internal.entity.TeamMember;
import com.yavor.server.team.internal.entity.TeamMemberId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TeamMemberRepository extends JpaRepository<TeamMember, TeamMemberId> {

    @Query("SELECT m FROM TeamMember m JOIN FETCH m.team t WHERE m.id.userId = :userId ORDER BY t.createdAt DESC, t.id")
    List<TeamMember> findAllByUserId(@Param("userId") UUID userId);

    @Query("SELECT m FROM TeamMember m WHERE m.id.teamId = :teamId ORDER BY m.joinedAt, m.id.userId")
    List<TeamMember> findAllByTeamId(@Param("teamId") UUID teamId);
}
