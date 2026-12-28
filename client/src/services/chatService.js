import { apiRequest, queryString } from './apiClient.js';

const messagePath = (teamId, messageId = '') => `/teams/${teamId}/chat/messages${messageId ? `/${messageId}` : ''}`;

export const chatService = {
    history: (teamId, before, signal) =>
        apiRequest(`${messagePath(teamId)}${queryString({ before, limit: 50 })}`, { signal }),
    send: (teamId, content) => apiRequest(messagePath(teamId), { method: 'POST', body: { content } }),
    edit: (teamId, messageId, content) =>
        apiRequest(messagePath(teamId, messageId), { method: 'PATCH', body: { content } }),
    remove: (teamId, messageId) => apiRequest(messagePath(teamId, messageId), { method: 'DELETE' })
};
