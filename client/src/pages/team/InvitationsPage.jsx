import { useToast } from '../../hooks/useToast.js';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useSearchParams } from 'react-router';
import { Inbox } from 'lucide-react';
import { teamService } from '../../services/teamService.js';
import { formatDate } from '../../utils/format.js';
import PageHeader from '../../components/ui/PageHeader.jsx';
import Badge from '../../components/ui/Badge.jsx';
import Button from '../../components/ui/Button.jsx';
import Alert from '../../components/ui/Alert.jsx';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/State.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from '../Page.module.css';

export default function InvitationsPage() {
    const queryClient = useQueryClient();
    const notify = useToast();
    const navigate = useNavigate();
    const [params, setParams] = useSearchParams();
    const token = params.get('token');
    const inbox = useQuery({
        queryKey: ['invitations', 'received'],
        queryFn: ({ signal }) => teamService.receivedInvitations(signal)
    });
    const resolved = useQuery({
        queryKey: ['invitations', 'resolve', token],
        enabled: Boolean(token && /^[A-Za-z0-9_-]{43}$/.test(token)),
        queryFn: ({ signal }) => teamService.resolveInvitation(token, signal),
        retry: false,
        staleTime: 30000
    });
    const response = useMutation({
        mutationFn: ({ id, accept }) => (accept ? teamService.acceptInvitation(id) : teamService.rejectInvitation(id)),
        onSuccess: (invitation, variables) => {
            notify(variables.accept ? 'Invitation accepted.' : 'Invitation rejected.');
            queryClient.invalidateQueries({ queryKey: ['invitations'] });
            queryClient.invalidateQueries({ queryKey: ['teams'] });
            setParams({});
            if (variables.accept) navigate(`/teams/${invitation.teamId}`);
        }
    });
    const rows = [...(inbox.data || [])];
    if (resolved.data && !rows.some(invitation => invitation.invitationId === resolved.data.invitationId))
        rows.unshift(resolved.data);
    return (
        <>
            <PageHeader title="Invitations" description="Review invitations to join a team." />
            <div className={styles.stack}>
                {token && !/^[A-Za-z0-9_-]{43}$/.test(token) && <Alert>Invalid invitation link.</Alert>}
                {token && resolved.isFetching && <LoadingState text="Resolving invitation…" />}
                {token && resolved.isError && <Alert error={resolved.error} />}
                <Alert error={response.error} />
                <section className={ui.card}>
                    {inbox.isPending && !rows.length ? (
                        <LoadingState />
                    ) : inbox.isError && !rows.length ? (
                        <ErrorState error={inbox.error} retry={inbox.refetch} />
                    ) : !rows.length ? (
                        <EmptyState
                            icon={Inbox}
                            title="No invitations"
                            description="Team invitations will appear here."
                        />
                    ) : (
                        <div className={ui.tableWrap}>
                            <table className={ui.table}>
                                <thead>
                                    <tr>
                                        <th>Team</th>
                                        <th>Invited by</th>
                                        <th>Expires</th>
                                        <th>Status</th>
                                        <th>Actions</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    {rows.map(invitation => (
                                        <tr
                                            key={invitation.invitationId}
                                            className={
                                                resolved.data?.invitationId === invitation.invitationId
                                                    ? styles.inviteHighlight
                                                    : ''
                                            }
                                        >
                                            <td>
                                                <strong>{invitation.teamName}</strong>
                                            </td>
                                            <td>{invitation.invitedByName}</td>
                                            <td>{formatDate(invitation.expiresAt)}</td>
                                            <td>
                                                <Badge value={invitation.status} />
                                            </td>
                                            <td>
                                                {invitation.status === 'PENDING' && (
                                                    <div className={styles.row}>
                                                        <Button
                                                            small
                                                            busy={
                                                                response.isPending &&
                                                                response.variables?.id === invitation.invitationId &&
                                                                response.variables?.accept
                                                            }
                                                            disabled={response.isPending}
                                                            onClick={() =>
                                                                response.mutate({
                                                                    id: invitation.invitationId,
                                                                    accept: true
                                                                })
                                                            }
                                                        >
                                                            Accept
                                                        </Button>
                                                        <Button
                                                            small
                                                            variant="secondary"
                                                            disabled={response.isPending}
                                                            onClick={() =>
                                                                response.mutate({
                                                                    id: invitation.invitationId,
                                                                    accept: false
                                                                })
                                                            }
                                                        >
                                                            Decline
                                                        </Button>
                                                    </div>
                                                )}
                                            </td>
                                        </tr>
                                    ))}
                                </tbody>
                            </table>
                        </div>
                    )}
                </section>
            </div>
        </>
    );
}
