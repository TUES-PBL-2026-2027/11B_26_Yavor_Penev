import { Search, X } from 'lucide-react';
import Button from '../ui/Button.jsx';
import pageStyles from '../../pages/Page.module.css';
import styles from '../../pages/admin/AdminPage.module.css';

export default function AdminUserFilters({ state }) {
    const { filters, search, setFilter, clear } = state;
    return (
        <>
            <div className={pageStyles.toolbar}>
                <label className={pageStyles.search}>
                    <Search strokeWidth={1.85} size={17} />
                    <input
                        placeholder="Search name or email"
                        aria-label="Search users"
                        maxLength={200}
                        value={search}
                        onChange={event => setFilter('search', event.target.value)}
                    />
                </label>
                <select
                    aria-label="Filter by system role"
                    className={pageStyles.smallSelect}
                    value={filters.role}
                    onChange={event => setFilter('role', event.target.value)}
                >
                    <option value="">All roles</option>
                    <option value="USER">User</option>
                    <option value="ADMIN">Admin</option>
                </select>
                <select
                    aria-label="Filter by account activity"
                    className={pageStyles.smallSelect}
                    value={filters.active === undefined ? '' : String(filters.active)}
                    onChange={event => setFilter('active', event.target.value)}
                >
                    <option value="">All accounts</option>
                    <option value="true">Active</option>
                    <option value="false">Inactive</option>
                </select>
                <select
                    aria-label="Filter by email verification"
                    className={pageStyles.smallSelect}
                    value={filters.emailVerified === undefined ? '' : String(filters.emailVerified)}
                    onChange={event => setFilter('emailVerified', event.target.value)}
                >
                    <option value="">All verification states</option>
                    <option value="true">Verified</option>
                    <option value="false">Unverified</option>
                </select>
                <Button variant="ghost" small onClick={clear}><X strokeWidth={1.85} size={15} /> Clear</Button>
            </div>
            <div className={styles.sortToolbar}>
                <label>
                    Sort by
                    <select className={pageStyles.smallSelect} value={filters.sortBy} onChange={event => setFilter('sortBy', event.target.value)}>
                        <option value="CREATED_AT">Created date</option>
                        <option value="UPDATED_AT">Updated date</option>
                        <option value="EMAIL">Email</option>
                        <option value="SYSTEM_ROLE">System role</option>
                    </select>
                </label>
                <label>
                    Order
                    <select className={pageStyles.smallSelect} value={filters.direction} onChange={event => setFilter('direction', event.target.value)}>
                        <option value="DESC">Descending</option>
                        <option value="ASC">Ascending</option>
                    </select>
                </label>
                <label>
                    Rows per page
                    <select className={pageStyles.smallSelect} value={filters.size} onChange={event => setFilter('size', event.target.value)}>
                        {[10, 20, 50, 100].map(size => <option key={size} value={size}>{size}</option>)}
                    </select>
                </label>
            </div>
        </>
    );
}
