import { Suspense } from 'react';
import { NavLink, Outlet } from 'react-router';
import { Activity, Users } from 'lucide-react';
import PageHeader from '../components/ui/PageHeader.jsx';
import { LoadingState } from '../components/ui/State.jsx';
import styles from './TeamLayout.module.css';

const tabs = [
    { to: '/admin', label: 'Overview', icon: Activity, end: true },
    { to: '/admin/users', label: 'Users', icon: Users }
];

export default function AdminLayout() {
    return (
        <>
            <PageHeader title="Administration" />
            <nav className={styles.tabs} aria-label="Administration navigation">
                {tabs.map(({ to, label, icon: Icon, end }) => (
                    <NavLink
                        key={to}
                        to={to}
                        end={end}
                        className={({ isActive }) => `${styles.tab} ${isActive ? styles.active : ''}`}
                    >
                        <Icon strokeWidth={1.85} size={18} />
                        {label}
                    </NavLink>
                ))}
            </nav>
            <Suspense fallback={<LoadingState />}>
                <Outlet />
            </Suspense>
        </>
    );
}
