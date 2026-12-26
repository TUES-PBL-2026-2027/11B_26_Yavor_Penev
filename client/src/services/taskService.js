import { apiRequest, queryString } from './apiClient.js';

const taskPath = (teamId, taskId = '') => `/teams/${teamId}/tasks${taskId ? `/${taskId}` : ''}`;

export const taskService = {
    statistics: (teamId, signal) => apiRequest(`${taskPath(teamId)}/statistics`, { signal }),
    list: (teamId, filters, signal) => apiRequest(`${taskPath(teamId)}${queryString(filters)}`, { signal }),
    personal: (filters, signal) => apiRequest(`/tasks/me${queryString(filters)}`, { signal }),
    get: (teamId, taskId, signal) => apiRequest(taskPath(teamId, taskId), { signal }),
    create: (teamId, body) => apiRequest(taskPath(teamId), { method: 'POST', body }),
    update: (teamId, taskId, body) => apiRequest(taskPath(teamId, taskId), { method: 'PATCH', body }),
    assign: (teamId, taskId, assigneeUserId) =>
        apiRequest(`${taskPath(teamId, taskId)}/assignee`, { method: 'PATCH', body: { assigneeUserId } }),
    unassign: (teamId, taskId) => apiRequest(`${taskPath(teamId, taskId)}/assignee`, { method: 'DELETE' }),
    status: (teamId, taskId, status) =>
        apiRequest(`${taskPath(teamId, taskId)}/status`, { method: 'PATCH', body: { status } }),
    approve: (teamId, taskId) => apiRequest(`${taskPath(teamId, taskId)}/approve`, { method: 'POST' }),
    remove: (teamId, taskId) => apiRequest(taskPath(teamId, taskId), { method: 'DELETE' }),
    kanban: (teamId, signal) => apiRequest(`/teams/${teamId}/kanban/statuses`, { signal }),
    configureKanban: (teamId, statuses) =>
        apiRequest(`/teams/${teamId}/kanban/statuses`, { method: 'PUT', body: { statuses } })
};
