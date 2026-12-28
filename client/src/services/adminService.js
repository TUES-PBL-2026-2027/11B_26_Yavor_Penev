import { apiRequest, queryString } from './apiClient.js';

const userPath = userId => `/admin/users/${encodeURIComponent(userId)}`;

export const adminService = {
    metrics: signal => apiRequest('/admin/metrics', { signal }),
    listUsers: (filters, signal) => apiRequest(`/admin/users${queryString(filters)}`, { signal }),
    getUser: (userId, signal) => apiRequest(userPath(userId), { signal }),
    updateRole: (userId, role) => apiRequest(`${userPath(userId)}/role`, { method: 'PATCH', body: { role } }),
    updateActivity: (userId, active) => apiRequest(`${userPath(userId)}/activity`, { method: 'PATCH', body: { active } })
};
