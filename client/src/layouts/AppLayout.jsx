import { Suspense, useEffect, useRef, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { Bell, ClipboardList, Home, Inbox, LogOut, Menu, Settings, ShieldCheck, Users, X } from 'lucide-react';
import { useAuth } from '../hooks/useAuth.js';
import { useInvitationUpdates } from '../hooks/useInvitationUpdates.js';
import { useToast } from '../hooks/useToast.js';
import { teamService } from '../services/teamService.js';
import { fullName } from '../utils/format.js';
import { isAdmin } from '../utils/permissions.js';
import Avatar from '../components/ui/Avatar.jsx';
import Button from '../components/ui/Button.jsx';
import Alert from '../components/ui/Alert.jsx';
import { LoadingState } from '../components/ui/State.jsx';
import styles from './AppLayout.module.css';

const navigation = [
    { to: '/', label: 'Dashboard', icon: Home, end: true },
    { to: '/teams', label: 'My teams', icon: Users },
    { to: '/tasks', label: 'My tasks', icon: ClipboardList },
    { to: '/invitations', label: 'Invitations', icon: Inbox }
];

export default function AppLayout() {
    const { user, logout } = useAuth();
    const notify = useToast();
    useInvitationUpdates(user.userId);
    const navigate = useNavigate();
    const location = useLocation();
    const [menuOpen, setMenuOpen] = useState(false);
    const menuButtonRef = useRef(null);
    useEffect(() => {
        if (!menuOpen) return;
        function escape(event) {
            if (event.key === 'Escape') {
                setMenuOpen(false);
                menuButtonRef.current?.focus();
            }
        }
        window.addEventListener('keydown', escape);
        return () => window.removeEventListener('keydown', escape);
    }, [menuOpen]);
    const [logoutBusy, setLogoutBusy] = useState(false);
    const [error, setError] = useState(null);
    const { data: invitations } = useQuery({
        queryKey: ['invitations', 'received'],
        queryFn: ({ signal }) => teamService.receivedInvitations(signal),
        refetchInterval: 30000
    });
    const pending = invitations?.filter(invitation => invitation.status === 'PENDING').length || 0;
    const pendingLabel = pending > 99 ? '99+' : pending;
    const previousInvitations = useRef(null);
    useEffect(() => {
        if (!invitations) return;
        const current = new Set(invitations.filter(invitation => invitation.status === 'PENDING').map(invitation => invitation.invitationId));
        if (previousInvitations.current) {
            const received = [...current].filter(id => !previousInvitations.current.has(id)).length;
            if (received) notify(received === 1 ? 'You have a new team invitation.' : `You have ${received} new team invitations.`, 'info');
        }
        previousInvitations.current = current;
    }, [invitations, notify]);
    const title = location.pathname.startsWith('/admin')
        ? 'Administration'
        : location.pathname.startsWith('/teams')
          ? 'Teams'
          : location.pathname.startsWith('/tasks')
            ? 'My tasks'
            : location.pathname.startsWith('/invitations')
              ? 'Invitations'
              : location.pathname.startsWith('/profile')
                ? 'Settings'
                : 'Dashboard';

    async function signOut() {
        setError(null);
        setLogoutBusy(true);
        try {
            await logout();
            navigate('/login', { replace: true });
        } catch (failure) {
            setError(failure);
        } finally {
            setLogoutBusy(false);
        }
    }

    return (
        <div className={styles.app}>
            {menuOpen && (
                <button className={styles.overlay} onClick={() => setMenuOpen(false)} aria-label="Close navigation" title="Close navigation" />
            )}
            <aside className={`${styles.sidebar} ${menuOpen ? styles.open : ''}`}>
                <Link to="/" className={styles.brand} onClick={() => setMenuOpen(false)}>
                    <img className={styles.brandMark} src={`${import.meta.env.BASE_URL}tms-logo.png`} alt="" />
                    <span>
                        TMS<small>Team workspace</small>
                    </span>
                </Link>
                <nav id="workspace-navigation" aria-label="Main navigation" className={styles.nav}>
                    <p className={styles.navLabel}>Workspace</p>
                    {navigation.map(({ to, label, icon: Icon, end }) => (
                        <NavLink
                            key={to}
                            to={to}
                            end={end}
                            onClick={() => setMenuOpen(false)}
                            className={({ isActive }) => `${styles.navLink} ${isActive ? styles.active : ''}`}
                        >
                            <Icon strokeWidth={1.85} size={19} />
                            <span>{label}</span>
                            {to === '/invitations' && pending > 0 && <span className={styles.count} aria-label={`${pending} pending invitations`}>{pendingLabel}</span>}
                        </NavLink>
                    ))}
                    {isAdmin(user.systemRole) && (
                        <>
                            <p className={styles.navLabel}>Administration</p>
                            <NavLink
                                to="/admin"
                                onClick={() => setMenuOpen(false)}
                                className={({ isActive }) => `${styles.navLink} ${isActive ? styles.active : ''}`}
                            >
                                <ShieldCheck strokeWidth={1.85} size={19} />
                                <span>Admin panel</span>
                            </NavLink>
                        </>
                    )}
                    <p className={styles.navLabel}>Account</p>
                    <NavLink
                        to="/profile"
                        onClick={() => setMenuOpen(false)}
                        className={({ isActive }) => `${styles.navLink} ${isActive ? styles.active : ''}`}
                    >
                        <Settings strokeWidth={1.85} size={19} />
                        <span>Profile & settings</span>
                    </NavLink>
                </nav>
                <div className={styles.sidebarFooter}>
                    <Link to="/profile" className={styles.userLink} onClick={() => setMenuOpen(false)}>
                        <Avatar name={fullName(user)} url={user.avatarUrl} />
                        <div className={styles.userText}>
                            <strong>{fullName(user)}</strong>
                            <small>{user.email}</small>
                        </div>
                    </Link>
                    <Button
                        variant="ghost"
                        iconOnly
                        aria-label="Sign out"
                        title="Sign out"
                        busy={logoutBusy}
                        onClick={signOut}
                    >
                        <LogOut strokeWidth={1.85} size={18} />
                    </Button>
                </div>
            </aside>
            <div className={styles.workspace}>
                <header className={styles.topbar}>
                    <div className={styles.topbarTitle}>
                        <button
                            className={styles.menuButton}
                            ref={menuButtonRef}
                            aria-controls="workspace-navigation"
                            onClick={() => setMenuOpen(value => !value)}
                            aria-label="Toggle navigation" title="Toggle navigation"
                            aria-expanded={menuOpen}
                        >
                            {menuOpen ? <X strokeWidth={1.85} size={23} /> : <Menu strokeWidth={1.85} size={23} />}
                        </button>
                        <span>Workspace</span>
                        <span className={styles.separator}>/</span>
                        <strong>{title}</strong>
                    </div>
                    <div className={styles.topbarActions}>
                        <Link className={styles.bell} to="/invitations" aria-label={`Invitations, ${pending} pending`} title={`${pending} pending invitations`}>
                            <Bell strokeWidth={1.85} size={23} aria-hidden="true" />
                            {pending > 0 && <span className={styles.bellCount} aria-hidden="true">{pendingLabel}</span>}
                        </Link>
                        <Link className={styles.topProfile} to="/profile" aria-label="Open profile" title="Open profile">
                            <Avatar name={fullName(user)} url={user.avatarUrl} />
                            <span>{fullName(user)}</span>
                        </Link>
                    </div>
                </header>
                <main className={styles.content}>
                    <Alert error={error} />
                    <Suspense fallback={<LoadingState />}>
                        <Outlet />
                    </Suspense>
                </main>
            </div>
        </div>
    );
}
