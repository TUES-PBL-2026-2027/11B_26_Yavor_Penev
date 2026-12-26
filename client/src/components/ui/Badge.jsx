import { label } from '../../utils/format.js';
import styles from './ui.module.css';

const colors = {
    ADMIN: 'blue',
    ACTIVE: 'green',
    INACTIVE: 'red',
    VERIFIED: 'green',
    UNVERIFIED: 'amber',
    LOCKED: 'amber',
    OWNER: 'blue',
    MANAGER: 'purple',
    MEMBER: '',
    IN_PROGRESS: 'blue',
    IN_TESTS: 'purple',
    IN_REVIEW: 'amber',
    APPROVED: 'green',
    DONE: 'green',
    HIGH: 'red',
    MEDIUM: 'amber',
    LOW: '',
    PENDING: 'amber',
    ACCEPTED: 'green',
    REJECTED: 'red',
    CANCELED: '',
    EXPIRED: '',
    OVERDUE: 'red'
};

export default function Badge({ value, children }) {
    return <span className={`${styles.badge} ${styles[colors[value]] || ''}`}>{children || label(value)}</span>;
}
