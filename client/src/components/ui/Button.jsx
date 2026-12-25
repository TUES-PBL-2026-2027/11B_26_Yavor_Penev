import { LoaderCircle } from 'lucide-react';
import styles from './ui.module.css';

export default function Button({
    children,
    variant = 'primary',
    busy = false,
    small = false,
    iconOnly = false,
    className = '',
    disabled,
    type = 'button',
    ...props
}) {
    return (
        <button
            {...props}
            type={type}
            disabled={disabled || busy}
            className={`${styles.button} ${styles[variant] || ''} ${small ? styles.small : ''} ${iconOnly ? styles.iconButton : ''} ${className}`}
        >
            {busy && <LoaderCircle size={16} className={styles.spinner} aria-hidden="true" />}
            {children}
        </button>
    );
}
