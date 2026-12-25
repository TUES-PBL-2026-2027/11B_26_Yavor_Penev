import { AlertCircle, Inbox, LoaderCircle } from 'lucide-react';
import Button from './Button.jsx';
import styles from './ui.module.css';

export function LoadingState({ text = 'Loading…' }) {
    return (
        <div className={styles.state} role="status">
            <LoaderCircle size={28} className={styles.spinner} />
            {text}
        </div>
    );
}

export function EmptyState({ title, description, icon: Icon = Inbox, action }) {
    return (
        <div className={styles.state}>
            <span className={styles.stateIcon}>
                <Icon size={22} />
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
