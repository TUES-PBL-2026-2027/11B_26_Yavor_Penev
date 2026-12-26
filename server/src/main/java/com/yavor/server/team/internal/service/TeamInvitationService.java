package com.yavor.server.team.internal.service;

import com.yavor.server.auth.api.AuthApi;
import com.yavor.server.auth.api.UserSummary;
import com.yavor.server.exception.custom.*;
import com.yavor.server.team.api.TeamRole;
import com.yavor.server.team.event.TeamInvitationEmailRequestedEvent;
import com.yavor.server.team.event.TeamInvitationChangedEvent;
import com.yavor.server.team.internal.dto.request.CreateTeamInvitationRequest;
import com.yavor.server.team.internal.dto.request.ResolveInvitationRequest;
import com.yavor.server.team.internal.dto.response.TeamInvitationResponse;
import com.yavor.server.team.internal.entity.InvitationStatus;
import com.yavor.server.team.internal.entity.Team;
import com.yavor.server.team.internal.entity.TeamInvitation;
import com.yavor.server.team.internal.entity.TeamMemberId;
import com.yavor.server.team.internal.repository.TeamInvitationRepository;
import com.yavor.server.team.internal.repository.TeamMemberRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TeamInvitationService {

    private final TeamInvitationRepository teamInvitationRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TeamAccessService teamAccessService;
    private final TeamMemberService teamMemberService;
    private final AuthApi authApi;
    private final ApplicationEventPublisher eventPublisher;
    private final long expirationDays;
    private final String invitationUrl;
    private final SecureRandom secureRandom = new SecureRandom();

    public TeamInvitationService(
            TeamInvitationRepository teamInvitationRepository,
            TeamMemberRepository teamMemberRepository,
            TeamAccessService teamAccessService,
            TeamMemberService teamMemberService,
            AuthApi authApi,
            ApplicationEventPublisher eventPublisher,
            @Value("${app.team.invitation-expiration-days}") long expirationDays,
            @Value("${app.team.invitation-url}") String invitationUrl
    ) {
        this.teamInvitationRepository = teamInvitationRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.teamAccessService = teamAccessService;
        this.teamMemberService = teamMemberService;
        this.authApi = authApi;
        this.eventPublisher = eventPublisher;
        this.expirationDays = expirationDays;
        this.invitationUrl = invitationUrl;
    }

    @Transactional
    public TeamInvitationResponse createInvitation(UUID teamId, UUID userId, CreateTeamInvitationRequest request) {
        Team team = teamAccessService.getTeamForUpdate(teamId);
        teamAccessService.requireOwner(teamId, userId);

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        UserSummary recipient = authApi.findUserByEmail(email)
                .filter(user -> user.active() && user.emailVerified())
                .orElseThrow(() -> new ResourceNotFoundException("No eligible registered user found for this email"));

        if (teamMemberRepository.existsById(new TeamMemberId(teamId, recipient.userId()))) {
            throw new DuplicateResourceException("User is already a team member");
        }

        Instant now = Instant.now();
        TeamInvitation previousInvitation = teamInvitationRepository.findByTeamIdAndEmailAndStatus(teamId, email, InvitationStatus.PENDING)
                .orElse(null);

        if (previousInvitation != null) {
            if (previousInvitation.getExpiresAt().isAfter(now)) {
                throw new DuplicateResourceException("A pending invitation already exists for this user");
            }

            previousInvitation.setStatus(InvitationStatus.EXPIRED);
            teamInvitationRepository.flush();
        }

        String rawToken = generateToken();
        TeamInvitation invitation = new TeamInvitation();
        invitation.setTeam(team);
        invitation.setInvitedByUserId(userId);
        invitation.setInvitedEmail(email);
        invitation.setTokenHash(hashToken(rawToken));
        invitation.setExpiresAt(now.plus(expirationDays, ChronoUnit.DAYS));

        TeamInvitation savedInvitation = teamInvitationRepository.save(invitation);
        UserSummary inviter = getUser(userId);
        String invitationLink = UriComponentsBuilder.fromUriString(invitationUrl)
                .queryParam("token", rawToken)
                .build()
                .toUriString();

        eventPublisher.publishEvent(new TeamInvitationChangedEvent(recipient.userId(), userId));
        sendInvitationAfterCommit(new TeamInvitationEmailRequestedEvent(recipient.userId(), email, team.getName(), fullName(inviter), invitationLink, expirationDays));

        return toResponse(savedInvitation, inviter, now);
    }

    @Transactional(readOnly = true)
    public List<TeamInvitationResponse> getSentInvitations(UUID teamId, UUID userId) {
        teamAccessService.requireOwner(teamId, userId);

        return toResponses(teamInvitationRepository.findAllByTeamId(teamId));
    }

    @Transactional(readOnly = true)
    public List<TeamInvitationResponse> getReceivedInvitations(UUID userId) {
        String email = getUser(userId).email().toLowerCase(Locale.ROOT);

        return toResponses(teamInvitationRepository.findAllByInvitedEmail(email));
    }

    @Transactional(readOnly = true)
    public TeamInvitationResponse resolveInvitation(UUID userId, ResolveInvitationRequest request) {
        TeamInvitation invitation = teamInvitationRepository.findByTokenHash(hashToken(request.token()))
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        requireRecipient(invitation, userId);
        Instant now = Instant.now();
        requirePending(invitation, now);

        return toResponse(invitation, getUser(invitation.getInvitedByUserId()), now);
    }

    @Transactional(noRollbackFor = InvitationExpiredException.class)
    public TeamInvitationResponse acceptInvitation(UUID invitationId, UUID userId) {
        TeamInvitation invitation = getInvitationForResponse(invitationId, userId);
        Instant now = Instant.now();
        requirePendingForUpdate(invitation, now);

        teamMemberService.addMember(invitation.getTeam(), userId, TeamRole.MEMBER);
        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitation.setRespondedAt(now);
        eventPublisher.publishEvent(new TeamInvitationChangedEvent(userId, invitation.getInvitedByUserId()));

        return toResponse(invitation, getUser(invitation.getInvitedByUserId()), now);
    }

    @Transactional(noRollbackFor = InvitationExpiredException.class)
    public TeamInvitationResponse rejectInvitation(UUID invitationId, UUID userId) {
        TeamInvitation invitation = getInvitationForResponse(invitationId, userId);
        Instant now = Instant.now();
        requirePendingForUpdate(invitation, now);

        invitation.setStatus(InvitationStatus.REJECTED);
        invitation.setRespondedAt(now);
        eventPublisher.publishEvent(new TeamInvitationChangedEvent(userId, invitation.getInvitedByUserId()));

        return toResponse(invitation, getUser(invitation.getInvitedByUserId()), now);
    }

    @Transactional(noRollbackFor = InvitationExpiredException.class)
    public void cancelInvitation(UUID teamId, UUID invitationId, UUID userId) {
        teamAccessService.getTeamForUpdate(teamId);
        teamAccessService.requireOwner(teamId, userId);
        TeamInvitation invitation = getInvitation(teamId, invitationId);
        Instant now = Instant.now();
        requirePendingForUpdate(invitation, now);

        invitation.setStatus(InvitationStatus.CANCELED);
        invitation.setRespondedAt(now);
        authApi.findUserByEmail(invitation.getInvitedEmail()).ifPresent(recipient ->
                eventPublisher.publishEvent(new TeamInvitationChangedEvent(recipient.userId(), userId)));
    }

    private TeamInvitation getInvitationForResponse(UUID invitationId, UUID userId) {
        UUID teamId = teamInvitationRepository.findTeamIdById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        // Serialize invitation responses with team membership changes.
        teamAccessService.getTeamForUpdate(teamId);
        TeamInvitation invitation = getInvitation(teamId, invitationId);
        requireRecipient(invitation, userId);

        return invitation;
    }

    private TeamInvitation getInvitation(UUID teamId, UUID invitationId) {
        return teamInvitationRepository.findByIdAndTeamId(invitationId, teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
    }

    private void requireRecipient(TeamInvitation invitation, UUID userId) {
        UserSummary user = getUser(userId);

        if (!user.active() || !user.emailVerified() || !invitation.getInvitedEmail().equalsIgnoreCase(user.email())) {
            throw new AccessDeniedException("This invitation belongs to another user");
        }
    }

    private void requirePendingForUpdate(TeamInvitation invitation, Instant now) {
        if (invitation.getStatus() == InvitationStatus.PENDING && !invitation.getExpiresAt().isAfter(now)) {
            invitation.setStatus(InvitationStatus.EXPIRED);
        }

        requirePending(invitation, now);
    }

    private void requirePending(TeamInvitation invitation, Instant now) {
        InvitationStatus status = effectiveStatus(invitation, now);

        if (status == InvitationStatus.EXPIRED) {
            throw new InvitationExpiredException("Invitation has expired");
        }

        if (status != InvitationStatus.PENDING) {
            throw new InvalidInvitationStateException("Invitation is no longer pending");
        }
    }

    private InvitationStatus effectiveStatus(TeamInvitation invitation, Instant now) {
        if (invitation.getStatus() == InvitationStatus.PENDING && !invitation.getExpiresAt().isAfter(now)) {
            return InvitationStatus.EXPIRED;
        }

        return invitation.getStatus();
    }

    private UserSummary getUser(UUID userId) {
        return authApi.findUserById(userId).orElseThrow(() -> new ResourceNotFoundException("User profile not found"));
    }

    private List<TeamInvitationResponse> toResponses(List<TeamInvitation> invitations) {
        List<UUID> inviterIds = invitations.stream().map(TeamInvitation::getInvitedByUserId).distinct().toList();
        Map<UUID, UserSummary> inviters = authApi.findUsersByIds(inviterIds).stream()
                .collect(Collectors.toMap(UserSummary::userId, Function.identity()));
        Instant now = Instant.now();

        return invitations.stream()
                .map(invitation -> toResponse(invitation, inviters.get(invitation.getInvitedByUserId()), now))
                .toList();
    }

    private TeamInvitationResponse toResponse(TeamInvitation invitation, UserSummary inviter, Instant now) {
        if (inviter == null) {
            throw new ResourceNotFoundException("Inviter profile not found");
        }

        return new TeamInvitationResponse(
                invitation.getId(),
                invitation.getTeam().getId(),
                invitation.getTeam().getName(),
                invitation.getInvitedByUserId(),
                fullName(inviter),
                invitation.getInvitedEmail(),
                effectiveStatus(invitation, now),
                invitation.getExpiresAt(),
                invitation.getCreatedAt(),
                invitation.getRespondedAt()
        );
    }

    private void sendInvitationAfterCommit(TeamInvitationEmailRequestedEvent event) {
        // Send only after the invitation can be opened by the recipient.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                eventPublisher.publishEvent(event);
            }
        });
    }

    private String fullName(UserSummary user) {
        return user.firstName() + " " + user.lastName();
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
