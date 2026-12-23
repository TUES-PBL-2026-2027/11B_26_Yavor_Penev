package com.yavor.server.auth.internal.service;

import com.yavor.server.auth.api.AuthApi;
import com.yavor.server.auth.api.ProfilePicture;
import com.yavor.server.auth.api.UserSummary;
import com.yavor.server.auth.internal.dto.request.UpdateProfileRequest;
import com.yavor.server.auth.internal.dto.response.ProfileResponse;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.entity.UserProfile;
import com.yavor.server.auth.internal.repository.UserProfileRepository;
import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class ProfileService implements AuthApi {

    private final UserProfileRepository userProfileRepository;
    private final AvatarService avatarService;

    public ProfileService(UserProfileRepository userProfileRepository, AvatarService avatarService) {
        this.userProfileRepository = userProfileRepository;
        this.avatarService = avatarService;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(UUID userId) {
        UserProfile profile = userProfileRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User profile not found"));

        return toProfileResponse(profile);
    }

    @Transactional
    public ProfileResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        if (request.firstName() == null && request.lastName() == null) {
            throw new InvalidRequestException("At least one profile field is required");
        }

        UserProfile profile = userProfileRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User profile not found"));

        if (request.firstName() != null) {
            profile.setFirstName(request.firstName().trim());
        }

        if (request.lastName() != null) {
            profile.setLastName(request.lastName().trim());
        }

        userProfileRepository.flush();

        return toProfileResponse(profile);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummary> findUserById(UUID userId) {
        return userProfileRepository.findById(userId).map(this::toUserSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummary> findUserByEmail(String email) {
        return userProfileRepository.findByUserEmail(email.trim().toLowerCase(Locale.ROOT)).map(this::toUserSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSummary> findUsersByIds(Collection<UUID> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }

        return userProfileRepository.findAllWithUserById(userIds).stream()
                .map(this::toUserSummary)
                .toList();
    }

    @Override
    public ProfilePicture getProfilePicture(UUID userId) {
        return avatarService.getAvatar(userId);
    }

    private ProfileResponse toProfileResponse(UserProfile profile) {
        User user = profile.getUser();

        return new ProfileResponse(
                user.getId(),
                user.getEmail(),
                profile.getFirstName(),
                profile.getLastName(),
                user.getSystemRole(),
                user.getEmailVerifiedAt() != null,
                "/api/v1/profile/avatar",
                profile.getAvatarPath() != null,
                profile.getCreatedAt(),
                profile.getUpdatedAt()
        );
    }

    private UserSummary toUserSummary(UserProfile profile) {
        User user = profile.getUser();

        return new UserSummary(
                user.getId(),
                user.getEmail(),
                profile.getFirstName(),
                profile.getLastName(),
                user.isActive(),
                user.getEmailVerifiedAt() != null,
                profile.getAvatarPath() != null
        );
    }
}
