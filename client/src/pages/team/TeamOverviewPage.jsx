import { useToast } from '../../hooks/useToast.js';
import { useState } from 'react';
import { Link, useNavigate, useOutletContext } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowRight, ClipboardList, LogOut } from 'lucide-react';
import { teamService } from '../../services/teamService.js';
import { taskService } from '../../services/taskService.js';
import TeamStatistics from '../../components/team/TeamStatistics.jsx';
import { formatDate, fullName } from '../../utils/format.js';
import { isOwner } from '../../utils/permissions.js';
import Avatar from '../../components/ui/Avatar.jsx';
import Badge from '../../components/ui/Badge.jsx';
import Button from '../../components/ui/Button.jsx';
import ConfirmDialog from '../../components/ui/ConfirmDialog.jsx';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/State.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from '../Page.module.css';

const filters = { page: 0, size: 5 };

export default function TeamOverviewPage() {
    const { team } = useOutletContext();
    const navigate = useNavigate();
    const queryClient = useQueryClient();
    const notify = useToast();
    const [confirm, setConfirm] = useState(false);
    const members = useQuery({
        queryKey: ['members', team.teamId],
        queryFn: ({ signal }) => teamService.members(team.teamId, signal),
        refetchInterval: 30000
    });
    const tasks = useQuery({
        queryKey: ['tasks', team.teamId, filters],
        queryFn: ({ signal }) => taskService.list(team.teamId, filters, signal)
    });
    const leave = useMutation({
        mutationFn: () => teamService.leave(team.teamId),
        onSuccess: () => {
            notify('You left the team.');
            queryClient.removeQueries({ queryKey: ['team', team.teamId] });
            queryClient.invalidateQueries({ queryKey: ['teams'] });
            queryClient.invalidateQueries({ queryKey: ['tasks'] });
            navigate('/teams');
        }
    });
    return (
        <div className={styles.stack}>
            <div className={styles.row}>
                <h2 className={styles.grow}>Team overview</h2>
                {!isOwner(team.role) && (
                    <Button variant="secondary" onClick={() => setConfirm(true)}>
                        <LogOut strokeWidth={1.85} size={16} /> Leave team
                    </Button>
                )}
            </div>
            <p className={styles.muted}>Created {formatDate(team.createdAt)} · <Badge value={team.role} /></p>
            <TeamStatistics teamId={team.teamId} members={members} />
            <div className={styles.twoColumn}>
                <section className={ui.card}>
                    <div className={styles.sectionHeader}>
                        <h2>Recent tasks</h2>
                        <Link to="tasks">
                            View tasks <ArrowRight strokeWidth={1.85} size={16} />
                        </Link>
                    </div>
                    {tasks.isPending ? (
                        <LoadingState />
                    ) : tasks.isError ? (
                        <ErrorState error={tasks.error} retry={tasks.refetch} />
                    ) : !tasks.data.items.length ? (
                        <EmptyState title="No tasks yet" icon={ClipboardList} />
                    ) : (
                        <div className={styles.list}>
                            {tasks.data.items.map(task => (
                                <Link to={`tasks?task=${task.taskId}`} className={styles.listRow} key={task.taskId}>
                                    <div className={styles.grow}>
                                        <strong>{task.title}</strong>
                                        <small className={styles.subtext}>{task.assigneeName || 'Unassigned'}</small>
                                    </div>
                                    <Badge value={task.overdue ? 'OVERDUE' : task.status} />
                                </Link>
                            ))}
                        </div>
                    )}
                </section>
                <section className={ui.card}>
                    <div className={styles.sectionHeader}>
                        <h2>Members</h2>
                        <Link to="members">
                            View members <ArrowRight strokeWidth={1.85} size={16} />
                        </Link>
                    </div>
                    {members.isPending ? (
                        <LoadingState />
                    ) : members.isError ? (
                        <ErrorState error={members.error} retry={members.refetch} />
                    ) : (
                        <div className={styles.list}>
                            {members.data.slice(0, 5).map(member => (
                                <Link
                                    to={`members?member=${member.userId}`}
                                    className={styles.listRow}
                                    key={member.userId}
                                >
                                    <Avatar name={fullName(member)} url={member.avatarUrl} />
                                    <div className={styles.grow}>
                                        <strong>{fullName(member)}</strong>
                                        <small className={styles.subtext}>{member.email}</small>
                                    </div>
                                    <Badge value={member.role} />
                                </Link>
                            ))}
                        </div>
                    )}
                </section>
            </div>
            {confirm && (
                <ConfirmDialog
                    title="Leave team?"
                    description={`You will lose access to ${team.name} and its tasks and chat.`}
                    confirmLabel="Leave team"
                    onClose={() => setConfirm(false)}
                    onConfirm={() => leave.mutate()}
                    busy={leave.isPending}
                    error={leave.error}
                />
            )}
        </div>
    );
}
