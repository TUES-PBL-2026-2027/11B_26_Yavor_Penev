import { useDeferredValue } from 'react';
import { useSearchParams } from 'react-router';

const roles = ['USER', 'ADMIN'];
const sortFields = ['CREATED_AT', 'UPDATED_AT', 'EMAIL', 'SYSTEM_ROLE'];

function booleanFilter(value) {
    return value === 'true' ? true : value === 'false' ? false : undefined;
}

export function useAdminUserFilters() {
    const [params, setParams] = useSearchParams();
    const search = (params.get('search') || '').slice(0, 200);
    const deferredSearch = useDeferredValue(search);
    const size = [10, 20, 50, 100].includes(Number(params.get('size'))) ? Number(params.get('size')) : 20;
    const pageValue = Number(params.get('page'));
    const page = Number.isSafeInteger(pageValue) && pageValue >= 0 && pageValue * size <= 2147483647 ? pageValue : 0;

    const filters = {
        page,
        size,
        search: deferredSearch.trim(),
        role: roles.includes(params.get('role')) ? params.get('role') : '',
        active: booleanFilter(params.get('active')),
        emailVerified: booleanFilter(params.get('emailVerified')),
        sortBy: sortFields.includes(params.get('sortBy')) ? params.get('sortBy') : 'CREATED_AT',
        direction: params.get('direction') === 'ASC' ? 'ASC' : 'DESC'
    };

    function setFilter(key, value) {
        setParams(previous => {
            const next = new URLSearchParams(previous);
            if (value === '' || value === null || value === undefined) next.delete(key);
            else next.set(key, String(value));
            if (key !== 'page') next.delete('page');
            return next;
        }, { replace: true });
    }

    function clear() {
        setParams(new URLSearchParams(), { replace: true });
    }

    return { filters, search, setFilter, clear };
}
