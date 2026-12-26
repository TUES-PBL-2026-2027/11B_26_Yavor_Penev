import { test } from 'node:test';
import assert from 'node:assert/strict';
import { summarizeStatistics } from '../src/utils/taskVisuals.js';

const members = [
    { userId: 'a', firstName: 'Alex', lastName: 'Example' },
    { userId: 'b', firstName: 'Sam', lastName: 'Example' }
];
const statuses = ['TODO', 'IN_PROGRESS', 'DONE'];

test('aggregates statuses and workload including unassigned and idle members', () => {
    const result = summarizeStatistics({ counts: [
        { assigneeUserId: 'a', status: 'TODO', count: 2 },
        { assigneeUserId: 'a', status: 'DONE', count: 3 },
        { assigneeUserId: null, status: 'TODO', count: 1 }
    ] }, members, statuses);
    assert.deepEqual(result.statuses.map(item => item.count), [3, 0, 3]);
    assert.deepEqual(result.workload.map(item => [item.id, item.done, item.remaining]), [['a', 3, 2], ['b', 0, 0], [null, 0, 1]]);
});

test('handles empty teams and hides unused unassigned row', () => {
    const result = summarizeStatistics({ counts: [] }, members, statuses);
    assert.deepEqual(result.statuses.map(item => item.count), [0, 0, 0]);
    assert.equal(result.workload.length, 2);
    assert.ok(result.workload.every(item => item.done === 0 && item.remaining === 0));
});
