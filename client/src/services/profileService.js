import { apiRequest } from './apiClient.js';

export const profileService = {
    get: signal => apiRequest('/profile', { signal }),
    update: body => apiRequest('/profile', { method: 'PATCH', body }),
    avatar: (url, signal) => apiRequest(url, { responseType: 'blob', signal }),
    uploadAvatar(file) {
        const body = new FormData();
        body.append('file', file);
        return apiRequest('/profile/avatar', { method: 'PUT', body });
    },
    removeAvatar: () => apiRequest('/profile/avatar', { method: 'DELETE' }),
    preferences: signal => apiRequest('/profile/notification-preferences', { signal }),
    updatePreferences: body => apiRequest('/profile/notification-preferences', { method: 'PATCH', body })
};
