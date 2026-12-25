import styles from './ui.module.css';

export default function Field({ label, htmlFor, error, hint, children }) {
    return (
        <div className={styles.field}>
            <label className={styles.label} htmlFor={htmlFor}>
                {label}
            </label>
            {children}
            {hint && <span className={styles.hint}>{hint}</span>}
            {error && (
                <span className={styles.fieldError} role="alert">
                    {error}
                </span>
            )}
        </div>
    );
}
