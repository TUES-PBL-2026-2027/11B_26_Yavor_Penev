export const statusColors = {
    TODO: 'var(--color-neutral)',
    IN_PROGRESS: 'var(--color-primary)',
    IN_TESTS: 'var(--color-purple)',
    IN_REVIEW: 'var(--color-warning)',
    APPROVED: 'var(--color-teal)',
    DONE: 'var(--color-success)'
};

export function summarizeStatistics(statistics, members, enabledStatuses) {
    const rows = statistics.counts;
    const statuses = enabledStatuses.map(status => ({ status, count: rows.filter(row => row.status === status).reduce((sum, row) => sum + row.count, 0) }));
    const people = [...members.map(member => ({ id: member.userId, name: [member.firstName, member.lastName].filter(Boolean).join(' ') || member.email })), { id: null, name: 'Unassigned' }];
    const workload = people.map(person => {
        const assigned = rows.filter(row => row.assigneeUserId === person.id);
        const done = assigned.filter(row => row.status === 'DONE').reduce((sum, row) => sum + row.count, 0);
        return { ...person, done, remaining: assigned.reduce((sum, row) => sum + row.count, 0) - done };
    }).filter(person => person.id !== null || person.done + person.remaining > 0);
    return { statuses, workload };
}
