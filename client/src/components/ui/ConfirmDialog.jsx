import Modal from './Modal.jsx';
import Button from './Button.jsx';
import Alert from './Alert.jsx';
import styles from './ui.module.css';

export default function ConfirmDialog({
    title,
    description,
    confirmLabel,
    onClose,
    onConfirm,
    busy,
    error,
    danger = true
}) {
    return (
        <Modal title={title} onClose={onClose} busy={busy}>
            <div className={styles.form}>
                <p>{description}</p>
                <Alert error={error} />
                <div className={styles.formActions}>
                    <Button variant="secondary" onClick={onClose} disabled={busy}>
                        Cancel
                    </Button>
                    <Button variant={danger ? 'danger' : 'primary'} onClick={onConfirm} busy={busy}>
                        {confirmLabel}
                    </Button>
                </div>
            </div>
        </Modal>
    );
}
