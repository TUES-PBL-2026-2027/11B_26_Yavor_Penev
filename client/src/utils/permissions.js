export const isOwner = role => role === 'OWNER';
export const isAdmin = role => role === 'ADMIN';
export const canManageTasks = role => role === 'OWNER' || role === 'MANAGER';

export function canChangeTaskStatus(role, task, userId) {
    return canManageTasks(role) || task.assigneeUserId === userId;
}

export function canMoveTask(role, task, userId, status, enabledStatuses) {
    if (!canChangeTaskStatus(role, task, userId) || !enabledStatuses.includes(status)) return false;
    if (task.status === status) return true;
    if (status === 'APPROVED') return canManageTasks(role) && task.status === 'IN_REVIEW';
    if (status === 'DONE' && enabledStatuses.includes('APPROVED')) return task.status === 'APPROVED';
    return true;
}
