import { Suspense } from 'react';
import { Link, NavLink, Outlet, useParams } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, ClipboardList, Inbox, LayoutGrid, MessageCircle, Settings, Users } from 'lucide-react';
import { teamService } from '../services/teamService.js';
import { isOwner } from '../utils/permissions.js';
import Badge from '../components/ui/Badge.jsx';
import { ErrorState, LoadingState } from '../components/ui/State.jsx';
import styles from './TeamLayout.module.css';
import pageStyles from '../pages/Page.module.css';

const tabs = [
    { path: '', name: 'Overview', icon: Users, end: true },
    { path: 'tasks', name: 'Tasks', icon: ClipboardList },
    { path: 'kanban', name: 'Kanban', icon: LayoutGrid },
    { path: 'members', name: 'Members', icon: Users },
    { path: 'chat', name: 'Chat', icon: MessageCircle },
    { path: 'invitations', name: 'Invitations', icon: Inbox, owner: true },
    { path: 'settings', name: 'Settings', icon: Settings, owner: true }
];

export default function TeamLayout() {
    const { teamId } = useParams();
    const query = useQuery({ queryKey: ['team', teamId], queryFn: ({ signal }) => teamService.get(teamId, signal) });
    if (query.isPending) return <LoadingState />;
    if (query.isError)
        return (
            <>
                <Link to="/teams" className={styles.back}>
                    <ArrowLeft strokeWidth={1.85} size={16} /> Back to teams
                </Link>
                <ErrorState error={query.error} retry={query.refetch} />
            </>
        );
    const team = query.data;
    return (
        <>
            <Link to="/teams" className={styles.back}>
                <ArrowLeft strokeWidth={1.85} size={16} /> My teams
            </Link>
            <header className={styles.teamHeader}>
                <div className={pageStyles.teamIcon}>{team.name.slice(0, 2).toUpperCase()}</div>
                <div className={styles.heading}>
                    <div>
                        <h1>{team.name}</h1>
                        <Badge value={team.role} />
                    </div>
                    {team.description && <p>{team.description}</p>}
                </div>
            </header>
            <nav className={styles.tabs} aria-label="Team navigation">
                {tabs
                    .filter(tab => !tab.owner || isOwner(team.role))
                    .map(({ path, name, icon: Icon, end }) => (
                        <NavLink
                            key={path}
                            to={path ? `/teams/${teamId}/${path}` : `/teams/${teamId}`}
                            end={end}
                            className={({ isActive }) => `${styles.tab} ${isActive ? styles.active : ''}`}
                        >
                            <Icon strokeWidth={1.85} size={17} />
                            {name}
                        </NavLink>
                    ))}
            </nav>
            <div className={styles.body}>
                <Suspense fallback={<LoadingState />}>
                    <Outlet context={{ team }} />
                </Suspense>
            </div>
        </>
    );
}
