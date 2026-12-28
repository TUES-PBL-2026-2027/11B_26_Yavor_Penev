import { cloneElement, isValidElement } from 'react';
import styles from './ui.module.css';

export default function Field({ label, htmlFor, error, hint, children }) {
    const hintId = hint && `${htmlFor}-hint`;
    const errorId = error && `${htmlFor}-error`;
    const control = isValidElement(children)
        ? cloneElement(children, {
              'aria-invalid': error ? true : children.props['aria-invalid'],
              'aria-describedby': [children.props['aria-describedby'], hintId, errorId].filter(Boolean).join(' ') || undefined
          })
        : children;
    return (
        <div className={styles.field}>
            <label className={styles.label} htmlFor={htmlFor}>
                {label}
            </label>
            {control}
            {hint && <span id={hintId} className={styles.hint}>{hint}</span>}
            {error && (
                <span id={errorId} className={styles.fieldError} role="alert">
                    {error}
                </span>
            )}
        </div>
    );
}
