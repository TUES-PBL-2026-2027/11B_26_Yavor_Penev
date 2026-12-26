import { AlertCircle, CheckCircle2, Info } from 'lucide-react';
import styles from './ui.module.css';

export default function Alert({ error, children, type = 'error' }) {
    const message = error?.message || children;
    if (!message) return null;
    const Icon = type === 'success' ? CheckCircle2 : type === 'info' ? Info : AlertCircle;
    return (
        <div role={type === 'error' ? 'alert' : 'status'} className={`${styles.alert} ${styles[type] || ''}`}>
            <Icon strokeWidth={1.85} size={17} /> <span>{message}</span>
        </div>
    );
}
