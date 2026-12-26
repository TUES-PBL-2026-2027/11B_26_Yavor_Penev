import { useToast } from '../../hooks/useToast.js';
import { useState } from 'react';
import { Link, useOutletContext, useSearchParams } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Search, UserMinus, UserPlus, Users } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth.js';
import { teamService } from '../../services/teamService.js';
import { formatDate, fullName } from '../../utils/format.js';
import { isOwner } from '../../utils/permissions.js';
import Avatar from '../../components/ui/Avatar.jsx';
import Badge from '../../components/ui/Badge.jsx';
import Button from '../../components/ui/Button.jsx';
import Alert from '../../components/ui/Alert.jsx';
import ConfirmDialog from '../../components/ui/ConfirmDialog.jsx';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/State.jsx';
import MemberProfileDialog from '../../components/team/MemberProfileDialog.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from '../Page.module.css';

export default function TeamMembersPage() {
    const { team } = useOutletContext();
    const { user } = useAuth();
    const queryClient = useQueryClient();
    const notify = useToast();
    const [params, setParams] = useSearchParams();
    const [search, setSearch] = useState('');
    const [confirmation, setConfirmation] = useState(null);
    const members = useQuery({
        queryKey: ['members', team.teamId],
        queryFn: ({ signal }) => teamService.members(team.teamId, signal)
    });
    function invalidate() {
        queryClient.invalidateQueries({ queryKey: ['members', team.teamId] });
        queryClient.invalidateQueries({ queryKey: ['member-profile', team.teamId] });
        queryClient.invalidateQueries({ queryKey: ['tasks'] });
    }
    const change = useMutation({
        mutationFn: ({ member, role }) =>
            role
                ? teamService.updateRole(team.teamId, member.userId, role)
                : teamService.removeMember(team.teamId, member.userId),
        onSuccess: (_, { role }) => {
            notify(role ? (role === 'MANAGER' ? 'Member promoted to manager.' : 'Manager demoted to member.') : 'Member removed.');
            invalidate();
            setConfirmation(null);
        }
    });
    const filtered = (members.data || []).filter(member =>
        `${fullName(member)} ${member.email}`.toLowerCase().includes(search.trim().toLowerCase())
    );
    const owner = isOwner(team.role);
    const memberId = params.get('member');
    return (
        <div className={styles.stack}>
            <div className={styles.row}>
                <h2 className={styles.grow}>Team members</h2>
                {owner && (
                    <Link className={ui.button} to={`/teams/${team.teamId}/invitations?new=1`}>
                        <UserPlus strokeWidth={1.85} size={18} /> Invite member
                    </Link>
                )}
            </div>
            <section className={ui.card}>
                <div className={styles.toolbar}>
                    <label className={styles.search}>
                        <Search strokeWidth={1.85} size={17} />
                        <input
                            aria-label="Search members"
                            placeholder="Search members"
                            value={search}
                            onChange={event => setSearch(event.target.value)}
                        />
                    </label>
                    <small className={styles.muted}>{members.data?.length ?? '—'} members</small>
                </div>
                {members.isPending ? (
                    <LoadingState />
                ) : members.isError ? (
                    <ErrorState error={members.error} retry={members.refetch} />
                ) : !filtered.length ? (
                    <EmptyState title="No matching members" icon={Users} action={search && <Button variant="secondary" onClick={() => setSearch('')}>Clear search</Button>} />
                ) : (
                    <div className={ui.tableWrap}>
                        <table className={ui.table}>
                            <thead>
                                <tr>
                                    <th>Member</th>
                                    <th>Role</th>
                                    <th>Joined</th>
                                    {owner && <th>Actions</th>}
                                </tr>
                            </thead>
                            <tbody>
                                {filtered.map(member => (
                                    <tr key={member.userId}>
                                        <td>
                                            <button
                                                className={ui.linkButton}
                                                onClick={() => setParams({ member: member.userId })}
                                            >
                                                <span className={styles.row}>
                                                    <Avatar name={fullName(member)} url={member.avatarUrl} />
                                                    <span>
                                                        <strong>
                                                            {fullName(member)}
                                                            {member.userId === user.userId && ' (you)'}
                                                        </strong>
                                                        <small className={styles.subtext}>{member.email}</small>
                                                    </span>
                                                </span>
                                            </button>
                                        </td>
                                        <td>
                                            <Badge value={member.role} />
                                        </td>
                                        <td>{formatDate(member.joinedAt)}</td>
                                        {owner && (
                                            <td>
                                                {!isOwner(member.role) && (
                                                    <div className={styles.row}>
                                                        <Button
                                                            variant="secondary"
                                                            small
                                                            disabled={change.isPending}
                                                            onClick={() => {
                                                                change.reset();
                                                                setConfirmation({
                                                                    member,
                                                                    role:
                                                                        member.role === 'MANAGER' ? 'MEMBER' : 'MANAGER'
                                                                });
                                                            }}
                                                        >
                                                            {member.role === 'MANAGER' ? 'Demote' : 'Promote'}
                                                        </Button>
                                                        <Button
                                                            variant="ghost"
                                                            small
                                                            iconOnly
                                                            title="Remove member"
                                                            aria-label={`Remove ${member.firstName}`}
                                                            disabled={change.isPending}
                                                            onClick={() => {
                                                                change.reset();
                                                                setConfirmation({ member });
                                                            }}
                                                        >
                                                            <UserMinus strokeWidth={1.85} size={17} />
                                                        </Button>
                                                    </div>
                                                )}
                                            </td>
                                        )}
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    </div>
                )}
            </section>
            {memberId && <MemberProfileDialog teamId={team.teamId} userId={memberId} onClose={() => setParams({})} />}
            {confirmation && (
                <ConfirmDialog
                    title={confirmation.role ? 'Change member role?' : 'Remove member?'}
                    description={
                        confirmation.role
                            ? `Change ${fullName(confirmation.member)} to ${confirmation.role.toLowerCase()}?`
                            : `${fullName(confirmation.member)} will lose access to this team.`
                    }
                    confirmLabel={confirmation.role ? 'Change role' : 'Remove member'}
                    danger={!confirmation.role}
                    onClose={() => setConfirmation(null)}
                    onConfirm={() => change.mutate(confirmation)}
                    busy={change.isPending}
                    error={change.error}
                />
            )}
            {!confirmation && <Alert error={change.error} />}
        </div>
    );
}
