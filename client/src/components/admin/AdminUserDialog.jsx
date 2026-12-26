import { useToast } from '../../hooks/useToast.js';
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminService } from '../../services/adminService.js';
import { useAuth } from '../../hooks/useAuth.js';
import { formatDateTime, fullName } from '../../utils/format.js';
import { isAdmin } from '../../utils/permissions.js';
import Alert from '../ui/Alert.jsx';
import Avatar from '../ui/Avatar.jsx';
import Badge from '../ui/Badge.jsx';
import Button from '../ui/Button.jsx';
import Modal from '../ui/Modal.jsx';
import { ErrorState, LoadingState } from '../ui/State.jsx';
import ui from '../ui/ui.module.css';
import pageStyles from '../../pages/Page.module.css';
import styles from '../../pages/admin/AdminPage.module.css';

export default function AdminUserDialog({ userId, onClose }) {
    const { user: administrator } = useAuth();
    const queryClient = useQueryClient();
    const notify = useToast();
    const [confirmation, setConfirmation] = useState(null);
    const [success, setSuccess] = useState('');
    const queryKey = ['admin', 'user', userId];
    const account = useQuery({
        queryKey,
        queryFn: ({ signal }) => adminService.getUser(userId, signal),
        retry: false
    });

    const change = useMutation({
        mutationFn: action => action.kind === 'role'
            ? adminService.updateRole(userId, action.value)
            : adminService.updateActivity(userId, action.value),
        onSuccess: async (updated, action) => {
            notify(action.kind === 'role' ? 'System role updated.' : 'Account activity updated.');
            queryClient.setQueryData(queryKey, updated);
            setConfirmation(null);
            setSuccess(action.kind === 'role' ? 'System role updated.' : 'Account activity updated.');
            await Promise.all([
                queryClient.invalidateQueries({ queryKey: ['admin', 'users'] }),
                queryClient.invalidateQueries({ queryKey: ['admin', 'metrics'] })
            ]);
        }
    });

    function choose(action) {
        change.reset();
        setSuccess('');
        setConfirmation(action);
    }

    function close() {
        if (!change.isPending) onClose();
    }

    if (account.isPending) {
        return <Modal title="User account" onClose={close}><LoadingState /></Modal>;
    }

    if (account.isError) {
        return <Modal title="User account" onClose={close}><ErrorState error={account.error} retry={account.refetch} /></Modal>;
    }

    const user = account.data;
    const self = administrator.userId === user.userId;
    const adminRole = isAdmin(user.systemRole);
    const eligibleForPromotion = user.active && user.emailVerified;
    const nextRole = adminRole ? 'USER' : 'ADMIN';
    const roleLabel = adminRole ? 'Demote to user' : 'Promote to admin';
    const activityLabel = user.active ? 'Deactivate account' : 'Activate account';

    return (
        <Modal title="User account" onClose={close} wide busy={change.isPending}>
            <div className={pageStyles.stack}>
                <div className={styles.accountHeader}>
                    <Avatar name={fullName(user)} large />
                    <div>
                        <h2>{fullName(user)}</h2>
                        <p className={pageStyles.muted}>{user.email}</p>
                        <div className={pageStyles.row}>
                            <Badge value={user.systemRole} />
                            <Badge value={user.active ? 'ACTIVE' : 'INACTIVE'} />
                            <Badge value={user.emailVerified ? 'VERIFIED' : 'UNVERIFIED'} />
                        </div>
                    </div>
                </div>
                <dl className={styles.accountDetails}>
                    <div><dt>Created</dt><dd>{formatDateTime(user.createdAt)}</dd></div>
                    <div><dt>Last updated</dt><dd>{formatDateTime(user.updatedAt)}</dd></div>
                    <div><dt>Last login or refresh</dt><dd>{formatDateTime(user.lastSessionActivityAt)}</dd></div>
                    <div><dt>Active sessions</dt><dd>{user.activeSessions}</dd></div>
                    <div><dt>Account lock expiry</dt><dd>{formatDateTime(user.lockedUntil)}</dd></div>
                    <div><dt>User ID</dt><dd>{user.userId}</dd></div>
                </dl>
                <div className={styles.accountActions}>
                    <h3>Account management</h3>
                    {self ? (
                        <p className={pageStyles.muted}>Your own system role and account activity are managed by another administrator.</p>
                    ) : (
                        <>
                            <div className={pageStyles.row}>
                                <Button
                                    variant="secondary"
                                    disabled={Boolean(confirmation) || change.isPending || (!adminRole && !eligibleForPromotion)}
                                    onClick={() => choose({ kind: 'role', value: nextRole, label: roleLabel })}
                                >
                                    {roleLabel}
                                </Button>
                                <Button
                                    variant={user.active ? 'danger' : 'primary'}
                                    disabled={Boolean(confirmation) || change.isPending}
                                    onClick={() => choose({ kind: 'activity', value: !user.active, label: activityLabel })}
                                >
                                    {activityLabel}
                                </Button>
                            </div>
                            {!adminRole && !eligibleForPromotion && <p className={pageStyles.muted}>Promotion requires an active account with a verified email address.</p>}
                        </>
                    )}
                    {confirmation && (
                        <div className={styles.confirmation}>
                            <h3>{confirmation.label}?</h3>
                            <p>{fullName(user)} will need to sign in again after this change. Existing sessions will be revoked.</p>
                            <Alert error={change.error} />
                            <div className={ui.formActions}>
                                <Button variant="secondary" disabled={change.isPending} onClick={() => setConfirmation(null)}>Cancel</Button>
                                <Button
                                    variant={confirmation.kind === 'activity' && !confirmation.value ? 'danger' : 'primary'}
                                    busy={change.isPending}
                                    onClick={() => change.mutate(confirmation)}
                                >
                                    {confirmation.label}
                                </Button>
                            </div>
                        </div>
                    )}
                    <Alert type="success">{success}</Alert>
                </div>
            </div>
        </Modal>
    );
}
