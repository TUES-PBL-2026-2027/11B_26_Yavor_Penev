import { apiRequest } from './apiClient.js';

export const teamService = {
    list: signal => apiRequest('/teams', { signal }),
    get: (teamId, signal) => apiRequest(`/teams/${teamId}`, { signal }),
    create: body => apiRequest('/teams', { method: 'POST', body }),
    update: (teamId, body) => apiRequest(`/teams/${teamId}`, { method: 'PATCH', body }),
    remove: teamId => apiRequest(`/teams/${teamId}`, { method: 'DELETE' }),
    members: (teamId, signal) => apiRequest(`/teams/${teamId}/members`, { signal }),
    memberProfile: (teamId, userId, signal) => apiRequest(`/teams/${teamId}/members/${userId}/profile`, { signal }),
    updateRole: (teamId, userId, role) =>
        apiRequest(`/teams/${teamId}/members/${userId}/role`, { method: 'PATCH', body: { role } }),
    removeMember: (teamId, userId) => apiRequest(`/teams/${teamId}/members/${userId}`, { method: 'DELETE' }),
    leave: teamId => apiRequest(`/teams/${teamId}/leave`, { method: 'POST' }),
    invite: (teamId, email) => apiRequest(`/teams/${teamId}/invitations`, { method: 'POST', body: { email } }),
    sentInvitations: (teamId, signal) => apiRequest(`/teams/${teamId}/invitations`, { signal }),
    cancelInvitation: (teamId, id) => apiRequest(`/teams/${teamId}/invitations/${id}`, { method: 'DELETE' }),
    receivedInvitations: signal => apiRequest('/team-invitations', { signal }),
    resolveInvitation: (token, signal) =>
        apiRequest('/team-invitations/resolve', { method: 'POST', body: { token }, signal }),
    acceptInvitation: id => apiRequest(`/team-invitations/${id}/accept`, { method: 'POST' }),
    rejectInvitation: id => apiRequest(`/team-invitations/${id}/reject`, { method: 'POST' })
};
