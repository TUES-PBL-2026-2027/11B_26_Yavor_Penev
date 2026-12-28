import { Suspense } from 'react';
import { Link, Outlet } from 'react-router';
import { LoadingState } from '../components/ui/State.jsx';
import styles from './AuthLayout.module.css';

export default function AuthLayout() {
    return (
        <main className={styles.layout}>
            <header className={styles.header}>
                <Link to="/login" className={styles.brand}>
                    <img className={styles.brandMark} src={`${import.meta.env.BASE_URL}tms-logo.png`} alt="" />
                    <strong>TMS</strong>
                </Link>
                <span className={styles.caption}>Team Management System</span>
            </header>
            <div className={styles.content}>
                <Suspense fallback={<LoadingState />}>
                    <Outlet />
                </Suspense>
            </div>
        </main>
    );
}
