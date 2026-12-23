package com.yavor.server.auth.internal.service;

import com.yavor.server.auth.api.ProfilePicture;
import com.yavor.server.auth.internal.entity.UserProfile;
import com.yavor.server.auth.internal.repository.UserProfileRepository;
import com.yavor.server.exception.custom.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Service
public class AvatarService {

    private final UserProfileRepository userProfileRepository;
    private final AvatarStorageService avatarStorageService;

    public AvatarService(UserProfileRepository userProfileRepository, AvatarStorageService avatarStorageService) {
        this.userProfileRepository = userProfileRepository;
        this.avatarStorageService = avatarStorageService;
    }

    @Transactional
    public ProfilePicture getAvatar(UUID userId) {
        UserProfile profile = userProfileRepository.findByIdForRead(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User profile not found"));

        return avatarStorageService.readAvatar(profile.getAvatarPath());
    }

    @Transactional
    public void uploadAvatar(UUID userId, MultipartFile file) {
        UserProfile profile = getProfileForUpdate(userId);
        String oldAvatar = profile.getAvatarPath();
        String newAvatar = avatarStorageService.storeAvatar(file);

        scheduleAvatarCleanup(oldAvatar, newAvatar);
        profile.setAvatarPath(newAvatar);
    }

    @Transactional
    public void removeAvatar(UUID userId) {
        UserProfile profile = getProfileForUpdate(userId);
        String oldAvatar = profile.getAvatarPath();

        scheduleAvatarCleanup(oldAvatar, null);
        profile.setAvatarPath(null);
    }

    private UserProfile getProfileForUpdate(UUID userId) {
        return userProfileRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User profile not found"));
    }

    private void scheduleAvatarCleanup(String oldAvatar, String newAvatar) {
        // Keep the file referenced by the database when the transaction finishes.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    avatarStorageService.deleteAvatar(oldAvatar);
                } else if (status == STATUS_ROLLED_BACK) {
                    avatarStorageService.deleteAvatar(newAvatar);
                }
            }
        });
    }
}
