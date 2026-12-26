import { useCallback, useEffect, useRef, useState } from 'react';
import { AlertCircle, CheckCircle2, Info, TriangleAlert, X } from 'lucide-react';
import { ToastContext } from './toastContext.js';
import styles from '../components/ui/ui.module.css';

function Toast({ toast, dismiss }) {
    useEffect(() => {
        const timer = window.setTimeout(() => dismiss(toast.id), 6000);
        return () => window.clearTimeout(timer);
    }, [toast.id, dismiss]);

    const variants = { success: [CheckCircle2, styles.toastSuccess], info: [Info, styles.toastInfo], warning: [TriangleAlert, styles.toastWarning], error: [AlertCircle, styles.toastError] };
    const [Icon, variant] = variants[toast.type] || variants.info;
    return (
        <div className={`${styles.toast} ${variant}`}>
            <Icon strokeWidth={1.85} size={22} aria-hidden="true" />
            <span className={styles.toastMessage}>{toast.message}</span>
            <button type="button" className={styles.toastDismiss} aria-label="Dismiss notification" title="Dismiss notification" onClick={() => dismiss(toast.id)}>
                <X strokeWidth={1.85} size={18} aria-hidden="true" />
            </button>
        </div>
    );
}

export default function ToastProvider({ children }) {
    const [toasts, setToasts] = useState([]);
    const nextId = useRef(0);
    const notify = useCallback((message, type = 'success') => {
        const id = ++nextId.current;
        setToasts(previous => previous.some(toast => toast.message === message && toast.type === type)
            ? previous : [...previous.slice(-2), { id, message, type }]);
    }, []);
    const dismiss = useCallback(id => {
        setToasts(previous => previous.filter(toast => toast.id !== id));
    }, []);

    return (
        <ToastContext.Provider value={notify}>
            {children}
            <div className={styles.toastRegion} aria-live="polite" aria-relevant="additions text">
                {toasts.map(toast => <Toast key={toast.id} toast={toast} dismiss={dismiss} />)}
            </div>
        </ToastContext.Provider>
    );
}
