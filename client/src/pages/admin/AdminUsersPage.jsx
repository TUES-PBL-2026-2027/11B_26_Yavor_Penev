import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { RefreshCw, Users } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth.js';
import { useAdminUserFilters } from '../../hooks/useAdminUserFilters.js';
import { adminService } from '../../services/adminService.js';
import { formatDateTime, fullName } from '../../utils/format.js';
import AdminUserFilters from '../../components/admin/AdminUserFilters.jsx';
import AdminUserDialog from '../../components/admin/AdminUserDialog.jsx';
import Avatar from '../../components/ui/Avatar.jsx';
import Badge from '../../components/ui/Badge.jsx';
import Button from '../../components/ui/Button.jsx';
import Pagination from '../../components/ui/Pagination.jsx';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/State.jsx';
import ui from '../../components/ui/ui.module.css';
import pageStyles from '../Page.module.css';
import styles from './AdminPage.module.css';

export default function AdminUsersPage() {
    const { user: administrator } = useAuth();
    const state = useAdminUserFilters();
    const { filters, setFilter } = state;
    const [selectedUserId, setSelectedUserId] = useState(null);
    const users = useQuery({
        queryKey: ['admin', 'users', filters],
        queryFn: ({ signal }) => adminService.listUsers(filters, signal),
        retry: false
    });

    return (
        <div className={pageStyles.stack}>
            <div className={styles.sectionHeading}>
                <h2>Users</h2>
                <Button variant="secondary" busy={users.isFetching} onClick={() => users.refetch()}>
                    {!users.isFetching && <RefreshCw strokeWidth={1.85} size={17} />} Refresh
                </Button>
            </div>
            <section className={ui.card}>
                <AdminUserFilters state={state} />
                {users.isPending ? (
                    <LoadingState text="Loading users…" />
                ) : users.isError ? (
                    <ErrorState error={users.error} retry={users.refetch} />
                ) : (
                    <>
                        {users.data.items.length === 0 ? (
                            <EmptyState icon={Users} title="No users found" description="Try adjusting your filters." action={<Button variant="secondary" onClick={state.clear}>Clear filters</Button>} />
                        ) : (
                            <div className={ui.tableWrap}>
                                <table className={`${ui.table} ${styles.usersTable}`}>
                                    <thead>
                                        <tr>
                                            <th>User</th>
                                            <th>Role</th>
                                            <th>Activity</th>
                                            <th>Email verification</th>
                                            <th>Last session activity</th>
                                            <th>Active sessions</th>
                                            <th>Actions</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {users.data.items.map(user => (
                                            <tr key={user.userId}>
                                                <td>
                                                    <div className={styles.userCell}>
                                                        <Avatar name={fullName(user)} />
                                                        <div>
                                                            <strong>{fullName(user)}{user.userId === administrator.userId && ' (you)'}</strong>
                                                            <small className={pageStyles.subtext}>{user.email}</small>
                                                        </div>
                                                    </div>
                                                </td>
                                                <td><Badge value={user.systemRole} /></td>
                                                <td><Badge value={user.active ? 'ACTIVE' : 'INACTIVE'} /></td>
                                                <td><Badge value={user.emailVerified ? 'VERIFIED' : 'UNVERIFIED'} /></td>
                                                <td>{formatDateTime(user.lastSessionActivityAt)}</td>
                                                <td>{user.activeSessions}</td>
                                                <td>
                                                    <Button variant="secondary" small onClick={() => setSelectedUserId(user.userId)} aria-label={`View account for ${user.email}`}>
                                                        View account
                                                    </Button>
                                                </td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </table>
                            </div>
                        )}
                        <Pagination
                            page={users.data.page}
                            size={users.data.size}
                            totalPages={users.data.totalPages}
                            totalElements={users.data.totalElements}
                            onPageChange={page => setFilter('page', page)}
                        />
                    </>
                )}
            </section>
            {selectedUserId && <AdminUserDialog key={selectedUserId} userId={selectedUserId} onClose={() => setSelectedUserId(null)} />}
        </div>
    );
}
