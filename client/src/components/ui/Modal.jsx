import { useEffect, useId, useRef } from 'react';
import { X } from 'lucide-react';
import Button from './Button.jsx';
import styles from './ui.module.css';

export default function Modal({ title, onClose, children, wide = false }) {
    const ref = useRef(null);
    const titleId = useId();
    useEffect(() => {
        const dialog = ref.current;
        dialog.showModal();
        return () => dialog.close();
    }, []);
    return (
        <dialog
            ref={ref}
            className={`${styles.dialog} ${wide ? styles.wide : ''}`}
            aria-labelledby={titleId}
            onCancel={event => {
                event.preventDefault();
                onClose();
            }}
        >
            <header className={styles.dialogHeader}>
                <h2 id={titleId} className={styles.dialogTitle}>
                    {title}
                </h2>
                <Button variant="ghost" iconOnly aria-label="Close dialog" onClick={onClose}>
                    <X size={20} />
                </Button>
            </header>
            <div className={styles.dialogBody}>{children}</div>
        </dialog>
    );
}
