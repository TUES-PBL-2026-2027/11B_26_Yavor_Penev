package com.yavor.server.team.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TeamApi {

    Optional<TeamSummary> findTeamById(UUID teamId);
    boolean isMember(UUID teamId, UUID userId);
    Optional<TeamRole> findMemberRole(UUID teamId, UUID userId);
    List<TeamMemberSummary> findMembers(UUID teamId);
    List<UUID> findTeamIdsByUser(UUID userId);
    void lockTeamForUpdate(UUID teamId);
}
