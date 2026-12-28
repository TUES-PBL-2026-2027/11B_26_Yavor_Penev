import { useToast } from '../../hooks/useToast.js';
import { useState } from 'react';
import { Link, useNavigate, useOutletContext } from 'react-router';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Trash2 } from 'lucide-react';
import { teamService } from '../../services/teamService.js';
import { isOwner } from '../../utils/permissions.js';
import Button from '../../components/ui/Button.jsx';
import ConfirmDialog from '../../components/ui/ConfirmDialog.jsx';
import TeamForm from '../../components/team/TeamForm.jsx';
import { EmptyState } from '../../components/ui/State.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from '../Page.module.css';

export default function TeamSettingsPage() {
    const { team } = useOutletContext();
    const queryClient = useQueryClient();
    const notify = useToast();
    const navigate = useNavigate();
    const [confirm, setConfirm] = useState(false);
    const update = useMutation({
        mutationFn: body => teamService.update(team.teamId, body),
        onSuccess: data => {
            notify('Team details updated.');
            queryClient.setQueryData(['team', team.teamId], data);
            queryClient.invalidateQueries({ queryKey: ['teams'] });
        }
    });
    const remove = useMutation({
        mutationFn: () => teamService.remove(team.teamId),
        onSuccess: () => {
            notify('Team deleted successfully.');
            queryClient.removeQueries({ queryKey: ['team', team.teamId] });
            queryClient.invalidateQueries({ queryKey: ['teams'] });
            queryClient.invalidateQueries({ queryKey: ['tasks'] });
            navigate('/teams');
        }
    });
    if (!isOwner(team.role))
        return (
            <div className={ui.card}>
                <EmptyState
                    title="Owner access required"
                    action={<Link to={`/teams/${team.teamId}`}>Back to overview</Link>}
                />
            </div>
        );
    return (
        <div className={styles.stack}>
            <section className={ui.card}>
                <header className={styles.sectionHeader}>
                    <h2>Team details</h2>
                </header>
                <div className={`${styles.sectionBody} ${styles.formMax}`}>
                    <TeamForm
                        key={`${team.name}-${team.description}`}
                        team={team}
                        onSubmit={update.mutate}
                        busy={update.isPending}
                        error={update.error}
                    />
                </div>
            </section>
            <section className={ui.card}>
                <header className={styles.sectionHeader}>
                    <h2>Delete team</h2>
                </header>
                <div className={styles.sectionBody}>
                    <div className={styles.row}>
                        <p className={`${styles.grow} ${styles.muted}`}>
                            Permanently remove this team, its tasks, invitations and messages.
                        </p>
                        <Button variant="danger" onClick={() => setConfirm(true)}>
                            <Trash2 strokeWidth={1.85} size={17} /> Delete team
                        </Button>
                    </div>
                </div>
            </section>
            {confirm && (
                <ConfirmDialog
                    title="Delete this team?"
                    description={`This will permanently delete ${team.name} and all its data.`}
                    confirmLabel="Delete team"
                    onClose={() => setConfirm(false)}
                    onConfirm={() => remove.mutate()}
                    busy={remove.isPending}
                    error={remove.error}
                />
            )}
        </div>
    );
}
