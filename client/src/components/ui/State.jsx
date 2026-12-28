import { AlertCircle, Inbox, LoaderCircle } from 'lucide-react';
import Button from './Button.jsx';
import styles from './ui.module.css';

export function LoadingState({ text = 'Loading…' }) {
    return (
        <div className={styles.state} role="status">
            <LoaderCircle strokeWidth={1.85} size={28} className={styles.spinner} />
            {text}
        </div>
    );
}

export function EmptyState({ title, description, icon: Icon = Inbox, action, error = false }) {
    return (
        <div className={`${styles.state} ${error ? styles.errorState : ''}`} role={error ? 'alert' : undefined}>
            <span className={styles.stateIcon}>
                <Icon strokeWidth={1.85} size={30} aria-hidden="true" />
            </span>
            <h2>{title}</h2>
            {description && <p>{description}</p>}
            {action}
        </div>
    );
}

export function ErrorState({ error, retry }) {
    return (
        <EmptyState
            error
            icon={AlertCircle}
            title="Unable to load"
            description={error?.message || 'Please try again.'}
            action={
                retry && (
                    <Button variant="secondary" onClick={retry}>
                        Try again
                    </Button>
                )
            }
        />
    );
}
