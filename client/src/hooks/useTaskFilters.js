import { useDeferredValue } from 'react';
import { useSearchParams } from 'react-router';

const statuses = ['TODO', 'IN_PROGRESS', 'IN_TESTS', 'IN_REVIEW', 'APPROVED', 'DONE'];
const priorities = ['LOW', 'MEDIUM', 'HIGH'];
const sortFields = ['CREATED_AT', 'UPDATED_AT', 'DUE_AT', 'PRIORITY', 'TITLE', 'STATUS'];

function dateBoundary(value, end = false) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value || '')) return undefined;
    const date = new Date(`${value}T${end ? '23:59:59.999' : '00:00:00'}`);
    return Number.isNaN(date.getTime()) ? undefined : date.toISOString();
}

export function useTaskFilters(personal = false) {
    const [params, setParams] = useSearchParams();
    const search = params.get('search') || '';
    const deferredSearch = useDeferredValue(search);
    const size = [10, 20, 50, 100].includes(Number(params.get('size'))) ? Number(params.get('size')) : 20;
    const pageValue = Number(params.get('page'));
    const page = Number.isSafeInteger(pageValue) && pageValue >= 0 && pageValue * size <= 2147483647 ? pageValue : 0;
    const status = params.get('status') || '';
    const priority = params.get('priority') || '';
    const sortBy = sortFields.includes(params.get('sortBy')) ? params.get('sortBy') : 'CREATED_AT';
    const direction = params.get('direction') === 'ASC' ? 'ASC' : 'DESC';
    const filters = {
        page,
        size,
        search: deferredSearch.slice(0, 200),
        status: statuses.includes(status) ? status : '',
        priority: priorities.includes(priority) ? priority : '',
        overdue: params.get('overdue') === 'true' ? true : params.get('overdue') === 'false' ? false : undefined,
        dueFrom: dateBoundary(params.get('dueFrom')),
        dueTo: dateBoundary(params.get('dueTo'), true),
        sortBy,
        direction,
        ...(personal
            ? { teamId: params.get('teamId') || '' }
            : {
                  assigneeUserId: params.get('assigneeUserId') || '',
                  unassigned: params.get('unassigned') === 'true' ? true : undefined
              })
    };

    function setFilter(key, value) {
        setParams(
            previous => {
                const next = new URLSearchParams(previous);
                if (value === '' || value === null || value === undefined) next.delete(key);
                else next.set(key, String(value));
                if (key !== 'page') next.delete('page');
                if (key === 'assigneeUserId') next.delete('unassigned');
                if (key === 'unassigned') next.delete('assigneeUserId');
                return next;
            },
            { replace: true }
        );
    }

    function clear() {
        setParams(
            previous => {
                const next = new URLSearchParams();
                if (previous.get('task')) next.set('task', previous.get('task'));
                if (previous.get('taskTeam')) next.set('taskTeam', previous.get('taskTeam'));
                return next;
            },
            { replace: true }
        );
    }

    return { filters, search, params, setParams, setFilter, clear };
}
