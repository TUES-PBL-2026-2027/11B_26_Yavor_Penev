import { useQuery } from '@tanstack/react-query';
import { ArrowRight, CalendarClock, CheckCircle2, ClipboardList, Plus, Users } from 'lucide-react';
import { Link } from 'react-router';
import { useAuth } from '../hooks/useAuth.js';
import { teamService } from '../services/teamService.js';
import { taskService } from '../services/taskService.js';
import { formatDate } from '../utils/format.js';
import PageHeader from '../components/ui/PageHeader.jsx';
import Badge from '../components/ui/Badge.jsx';
import { EmptyState, ErrorState, LoadingState } from '../components/ui/State.jsx';
import ui from '../components/ui/ui.module.css';
import styles from './Page.module.css';

const latestFilters = { page: 0, size: 5, sortBy: 'CREATED_AT', direction: 'DESC' };

export default function DashboardPage() {
    const { user } = useAuth();
    const teams = useQuery({ queryKey: ['teams'], queryFn: ({ signal }) => teamService.list(signal) });
    const tasks = useQuery({
        queryKey: ['tasks', 'personal', latestFilters],
        queryFn: ({ signal }) => taskService.personal(latestFilters, signal)
    });
    const overdue = useQuery({
        queryKey: ['tasks', 'personal', { overdue: true, size: 1 }],
        queryFn: ({ signal }) => taskService.personal({ overdue: true, size: 1 }, signal)
    });
    const completed = useQuery({
        queryKey: ['tasks', 'personal', { status: 'DONE', size: 1 }],
        queryFn: ({ signal }) => taskService.personal({ status: 'DONE', size: 1 }, signal)
    });
    const stats = [
        { name: 'My teams', query: teams, value: teams.data?.length, icon: Users, to: '/teams' },
        {
            name: 'Assigned tasks',
            query: tasks,
            value: tasks.data?.totalElements,
            icon: ClipboardList,
            to: '/tasks'
        },
        {
            name: 'Overdue tasks',
            query: overdue,
            value: overdue.data?.totalElements,
            icon: CalendarClock,
            to: '/tasks?overdue=true',
            urgent: overdue.data?.totalElements > 0,
            tone: overdue.data?.totalElements > 0 ? styles.dangerIcon : styles.neutralIcon
        },
        {
            name: 'Completed tasks',
            query: completed,
            value: completed.data?.totalElements,
            icon: CheckCircle2,
            to: '/tasks?status=DONE',
            tone: styles.successIcon
        }
    ];
    const failedStats = [teams, tasks, overdue, completed].filter(query => query.isError);
    const assigned = tasks.data?.totalElements;
    const finished = completed.data?.totalElements;
    const showProgress = !tasks.isError && !completed.isError && assigned !== undefined && finished !== undefined;
    const progress = showProgress && assigned > 0 ? Math.min(finished / assigned, 1) : 0;
    return (
        <>
            <PageHeader
                title={`Welcome, ${user.firstName}`}
                action={
                    <Link className={ui.button} to="/teams?new=1">
                        <Plus strokeWidth={1.85} size={18} /> New team
                    </Link>
                }
            />
            <div className={styles.stack}>
                <div className={styles.stats}>
                    {stats.map(({ name, value, icon: Icon, to, urgent, tone, query }) => (
                        <Link key={name} to={to} className={`${ui.card} ${styles.stat} ${styles.statLink}`}>
                            <div className={styles.statTop}>
                                {name}
                                <span className={`${styles.statIcon} ${tone || ''}`}>
                                    <Icon strokeWidth={1.85} size={24} aria-hidden="true" />
                                </span>
                            </div>
                            <div className={styles.statBottom}>
                                <span className={`${styles.statValue} ${urgent ? styles.overdueValue : ''}`}>
                                    {query.isError ? <small className={styles.statStatus}>Unavailable</small> : query.isPending ? <small className={styles.statStatus}>Loading…</small> : value ?? '—'}
                                </span>
                                <ArrowRight strokeWidth={1.85} size={20} aria-hidden="true" />
                            </div>
                        </Link>
                    ))}
                </div>
                {failedStats.length > 0 && <ErrorState error={failedStats[0].error} retry={() => failedStats.forEach(query => { void query.refetch(); })} />}
                {showProgress && (
                    <section className={`${ui.card} ${styles.completion}`}>
                        <div className={styles.completionHeader}>
                            <h2>Task completion</h2>
                            <strong>{Math.round(progress * 100)}%</strong>
                        </div>
                        <progress className={styles.completionProgress} value={progress} max={1} aria-label="Assigned tasks completed" />
                        <p className={styles.muted}>{finished} of {assigned} assigned tasks completed</p>
                    </section>
                )}
                <div className={styles.twoColumn}>
                    <section className={ui.card}>
                        <div className={styles.sectionHeader}>
                            <h2>Recent tasks</h2>
                            <Link to="/tasks">
                                View all <ArrowRight strokeWidth={1.85} size={15} />
                            </Link>
                        </div>
                        {tasks.isPending ? (
                            <LoadingState />
                        ) : tasks.isError ? (
                            <ErrorState error={tasks.error} retry={tasks.refetch} />
                        ) : tasks.data.items.length === 0 ? (
                            <EmptyState
                                icon={ClipboardList}
                                title="No tasks assigned"
                                description="Tasks assigned to you will appear here."
                            />
                        ) : (
                            <div className={styles.list}>
                                {tasks.data.items.map(task => (
                                    <Link
                                        key={task.taskId}
                                        to={`/teams/${task.teamId}/tasks?task=${task.taskId}`}
                                        className={styles.listRow}
                                    >
                                        <span className={styles.statIcon}>
                                            <ClipboardList strokeWidth={1.85} size={18} />
                                        </span>
                                        <div className={styles.grow}>
                                            <strong>{task.title}</strong>
                                            <small className={styles.subtext}>
                                                {teams.data?.find(team => team.teamId === task.teamId)?.name || 'Team'}{' '}
                                                · {task.dueAt ? `Due ${formatDate(task.dueAt)}` : 'No deadline'}
                                            </small>
                                        </div>
                                        <Badge value={task.overdue ? 'OVERDUE' : task.status} />
                                    </Link>
                                ))}
                            </div>
                        )}
                    </section>
                    <section className={ui.card}>
                        <div className={styles.sectionHeader}>
                            <h2>My teams</h2>
                            <Link to="/teams">
                                View all <ArrowRight strokeWidth={1.85} size={15} />
                            </Link>
                        </div>
                        {teams.isPending ? (
                            <LoadingState />
                        ) : teams.isError ? (
                            <ErrorState error={teams.error} retry={teams.refetch} />
                        ) : teams.data.length === 0 ? (
                            <EmptyState
                                icon={Users}
                                title="No teams yet"
                                action={
                                    <Link to="/teams?new=1" className={`${ui.button} ${ui.secondary}`}>
                                        Create a team
                                    </Link>
                                }
                            />
                        ) : (
                            <div className={styles.list}>
                                {teams.data.slice(0, 5).map(team => (
                                    <Link to={`/teams/${team.teamId}`} key={team.teamId} className={styles.listRow}>
                                        <span className={styles.teamIcon}>{team.name.slice(0, 2).toUpperCase()}</span>
                                        <div className={styles.grow}>
                                            <strong>{team.name}</strong>
                                            <small className={styles.subtext}>
                                                {team.description || 'Team workspace'}
                                            </small>
                                        </div>
                                        <Badge value={team.role} />
                                    </Link>
                                ))}
                            </div>
                        )}
                    </section>
                </div>
            </div>
        </>
    );
}
