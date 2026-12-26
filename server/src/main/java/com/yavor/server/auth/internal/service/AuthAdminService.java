package com.yavor.server.auth.internal.service;

import com.yavor.server.auth.api.AdminUserSummary;
import com.yavor.server.auth.api.AuthAdminApi;
import com.yavor.server.auth.api.AuthMetrics;
import com.yavor.server.auth.api.SystemRole;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.entity.UserProfile;
import com.yavor.server.auth.internal.repository.RefreshSessionRepository;
import com.yavor.server.auth.internal.repository.UserProfileRepository;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.auth.internal.repository.UserSessionActivity;
import com.yavor.server.auth.internal.repository.UserSpecifications;
import com.yavor.server.exception.custom.AccessDeniedException;
import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AuthAdminService implements AuthAdminApi {

    private static final Logger logger = LoggerFactory.getLogger(AuthAdminService.class);

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final RefreshSessionRepository refreshSessionRepository;
    private final RefreshSessionService refreshSessionService;

    public AuthAdminService(UserRepository userRepository, UserProfileRepository userProfileRepository,
                            RefreshSessionRepository refreshSessionRepository, RefreshSessionService refreshSessionService) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.refreshSessionRepository = refreshSessionRepository;
        this.refreshSessionService = refreshSessionService;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AdminUserSummary> findUsers(UUID administratorId, String search, SystemRole role, Boolean active, Boolean emailVerified, Pageable pageable) {
        requireAdministrator(administratorId);
        Page<User> users = userRepository.findAll(UserSpecifications.filter(search, role, active, emailVerified), pageable);
        Map<UUID, AdminUserSummary> summaries = toSummaries(users.getContent()).stream()
                .collect(Collectors.toMap(AdminUserSummary::userId, Function.identity()));
        return users.map(user -> summaries.get(user.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminUserSummary getUser(UUID administratorId, UUID targetUserId) {
        requireAdministrator(administratorId);
        return toSummary(userRepository.findById(targetUserId).orElseThrow(() -> new ResourceNotFoundException("User not found")));
    }

    @Override
    @Transactional
    public AdminUserSummary updateRole(UUID administratorId, UUID targetUserId, SystemRole role) {
        User user = getTargetForUpdate(administratorId, targetUserId);
        if (role == SystemRole.ADMIN && (!user.isActive() || user.getEmailVerifiedAt() == null)) {
            throw new InvalidRequestException("Only active users with verified email addresses can become administrators");
        }

        if (user.getSystemRole() != role) {
            user.setSystemRole(role);
            userRepository.flush();
            refreshSessionService.revokeAllSessions(user.getId());
            logger.info("Administrator {} changed the system role of user {} to {}", administratorId, targetUserId, role);
        }

        return toSummary(user);
    }

    @Override
    @Transactional
    public AdminUserSummary updateActivity(UUID administratorId, UUID targetUserId, boolean active) {
        User user = getTargetForUpdate(administratorId, targetUserId);

        if (user.isActive() != active) {
            user.setActive(active);
            userRepository.flush();
            refreshSessionService.revokeAllSessions(user.getId());
            logger.info("Administrator {} changed the activity of user {} to {}", administratorId, targetUserId, active);
        }

        return toSummary(user);
    }

    @Override
    @Transactional(readOnly = true)
    public AuthMetrics getMetrics(UUID administratorId, Instant now) {
        requireAdministrator(administratorId);
        return new AuthMetrics(userRepository.count(), userRepository.countByActiveTrue(), userRepository.countByActiveFalse(),
                userRepository.countByEmailVerifiedAtIsNotNull(), userRepository.countBySystemRole(SystemRole.ADMIN), refreshSessionRepository.countActiveSessions(now));
    }

    private void requireAdministrator(UUID administratorId) {
        if (!userRepository.existsByIdAndSystemRoleAndActiveTrueAndEmailVerifiedAtIsNotNull(administratorId, SystemRole.ADMIN)) {
            throw new AccessDeniedException("Administrator access is required");
        }
    }

    private User getTargetForUpdate(UUID administratorId, UUID targetUserId) {
        if (administratorId.equals(targetUserId)) {
            throw new AccessDeniedException("Administrators cannot change their own system role or account activity");
        }

        // Lock both accounts in a consistent order before checking administrative authority.
        List<User> users = userRepository.findAllByIdForUpdate(List.of(administratorId, targetUserId));
        requireAdministrator(administratorId);
        return users.stream().filter(user -> user.getId().equals(targetUserId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private AdminUserSummary toSummary(User user) {
        return toSummaries(List.of(user)).getFirst();
    }

    private List<AdminUserSummary> toSummaries(List<User> users) {
        if (users.isEmpty()) {
            return List.of();
        }

        List<UUID> userIds = users.stream().map(User::getId).toList();
        Map<UUID, UserProfile> profiles = userProfileRepository.findAllWithUserById(userIds).stream()
                .collect(Collectors.toMap(UserProfile::getUserId, Function.identity()));
        Map<UUID, UserSessionActivity> activities = refreshSessionRepository.findUserSessionActivity(userIds, Instant.now()).stream()
                .collect(Collectors.toMap(UserSessionActivity::userId, Function.identity()));

        return users.stream().map(user -> {
            UserProfile profile = profiles.get(user.getId());
            UserSessionActivity activity = activities.get(user.getId());
            boolean emailVerified = user.getEmailVerifiedAt() != null;
            long activeSessions = activity == null || !user.isActive() || !emailVerified ? 0 : activity.activeSessions();

            return new AdminUserSummary(user.getId(), user.getEmail(), profile == null ? null : profile.getFirstName(),
                    profile == null ? null : profile.getLastName(), user.getSystemRole(), user.isActive(), emailVerified,
                    user.getLockedUntil(), user.getCreatedAt(), user.getUpdatedAt(),
                    activity == null ? null : activity.lastSessionActivityAt(), activeSessions);
        }).toList();
    }
}
