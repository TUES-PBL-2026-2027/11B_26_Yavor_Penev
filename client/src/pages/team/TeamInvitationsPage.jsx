import { useToast } from '../../hooks/useToast.js';
import { useState } from 'react';
import { Link, useOutletContext, useSearchParams } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Mail, Plus } from 'lucide-react';
import { teamService } from '../../services/teamService.js';
import { formatDate } from '../../utils/format.js';
import { isOwner } from '../../utils/permissions.js';
import Button from '../../components/ui/Button.jsx';
import Modal from '../../components/ui/Modal.jsx';
import Field from '../../components/ui/Field.jsx';
import Alert from '../../components/ui/Alert.jsx';
import Badge from '../../components/ui/Badge.jsx';
import ConfirmDialog from '../../components/ui/ConfirmDialog.jsx';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/State.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from '../Page.module.css';

function InviteForm({ onClose, teamId }) {
    const queryClient = useQueryClient();
    const notify = useToast();
    const {
        register,
        handleSubmit,
        formState: { errors }
    } = useForm();
    const invite = useMutation({
        mutationFn: ({ email }) => teamService.invite(teamId, email),
        onSuccess: () => {
            notify('Invitation sent.');
            queryClient.invalidateQueries({ queryKey: ['invitations', 'sent', teamId] });
            onClose();
        },
        onError: () => queryClient.invalidateQueries({ queryKey: ['invitations', 'sent', teamId] })
    });
    return (
        <Modal title="Invite a team member" onClose={onClose} busy={invite.isPending}>
            <form className={ui.form} onSubmit={handleSubmit(data => { if (!invite.isPending) invite.mutate(data); })} noValidate>
                <p className={styles.muted}>Invite a registered user by their email address.</p>
                <Alert error={invite.error} />
                <Field
                    label="Email"
                    htmlFor="invite-email"
                    error={errors.email?.message || invite.error?.fieldErrors?.email}
                >
                    <input
                        id="invite-email"
                        placeholder="teammate@example.com"
                        type="email"
                        {...register('email', {
                            required: 'Enter an email address.',
                            pattern: { value: /^\S+@\S+\.\S+$/, message: 'Enter a valid email address.' }
                        })}
                    />
                </Field>
                <div className={ui.formActions}>
                    <Button variant="secondary" onClick={onClose} disabled={invite.isPending}>
                        Cancel
                    </Button>
                    <Button type="submit" busy={invite.isPending}>
                        Send invitation
                    </Button>
                </div>
            </form>
        </Modal>
    );
}

export default function TeamInvitationsPage() {
    const { team } = useOutletContext();
    const queryClient = useQueryClient();
    const notify = useToast();
    const [params, setParams] = useSearchParams();
    const [cancelId, setCancelId] = useState(null);
    const owner = isOwner(team.role);
    const invitations = useQuery({
        queryKey: ['invitations', 'sent', team.teamId],
        enabled: owner,
        queryFn: ({ signal }) => teamService.sentInvitations(team.teamId, signal),
        refetchInterval: 30000
    });
    const cancel = useMutation({
        mutationFn: id => teamService.cancelInvitation(team.teamId, id),
        onSuccess: () => {
            notify('Invitation canceled.');
            queryClient.invalidateQueries({ queryKey: ['invitations', 'sent', team.teamId] });
            setCancelId(null);
        }
    });
    if (!owner)
        return (
            <EmptyState
                title="Owner access required"
                action={<Link to={`/teams/${team.teamId}`}>Back to overview</Link>}
            />
        );
    return (
        <div className={styles.stack}>
            <div className={styles.row}>
                <h2 className={styles.grow}>Sent invitations</h2>
                <Button onClick={() => setParams({ new: '1' })}>
                    <Plus strokeWidth={1.85} size={18} /> Invite member
                </Button>
            </div>
            <section className={ui.card}>
                {invitations.isPending ? (
                    <LoadingState />
                ) : invitations.isError ? (
                    <ErrorState error={invitations.error} retry={invitations.refetch} />
                ) : !invitations.data.length ? (
                    <EmptyState
                        icon={Mail}
                        title="No invitations sent"
                        description="Invite registered users to join this team."
                        action={<Button onClick={() => setParams({ new: '1' })}>Invite member</Button>}
                    />
                ) : (
                    <div className={ui.tableWrap}>
                        <table className={ui.table}>
                            <thead>
                                <tr>
                                    <th>Email</th>
                                    <th>Sent</th>
                                    <th>Expires</th>
                                    <th>Status</th>
                                    <th></th>
                                </tr>
                            </thead>
                            <tbody>
                                {invitations.data.map(invitation => (
                                    <tr key={invitation.invitationId}>
                                        <td>
                                            <strong>{invitation.invitedEmail}</strong>
                                        </td>
                                        <td>{formatDate(invitation.createdAt)}</td>
                                        <td>{formatDate(invitation.expiresAt)}</td>
                                        <td>
                                            <Badge value={invitation.status} />
                                        </td>
                                        <td>
                                            {invitation.status === 'PENDING' && (
                                                <Button
                                                    small
                                                    variant="secondary"
                                                    onClick={() => {
                                                        cancel.reset();
                                                        setCancelId(invitation.invitationId);
                                                    }}
                                                >
                                                    Cancel
                                                </Button>
                                            )}
                                        </td>
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    </div>
                )}
            </section>
            {params.get('new') === '1' && <InviteForm teamId={team.teamId} onClose={() => setParams({})} />}
            {cancelId && (
                <ConfirmDialog
                    title="Cancel invitation?"
                    description="The recipient will no longer be able to accept this invitation."
                    confirmLabel="Cancel invitation"
                    onClose={() => setCancelId(null)}
                    onConfirm={() => cancel.mutate(cancelId)}
                    busy={cancel.isPending}
                    error={cancel.error}
                />
            )}
        </div>
    );
}
