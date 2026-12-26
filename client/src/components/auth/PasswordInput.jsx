import { useState } from 'react';
import { Eye, EyeOff } from 'lucide-react';
import styles from '../../pages/auth/AuthPage.module.css';

export default function PasswordInput(props) {
    const [visible, setVisible] = useState(false);
    const Icon = visible ? EyeOff : Eye;
    return (
        <div className={styles.password}>
            <input {...props} type={visible ? 'text' : 'password'} />
            <button
                type="button"
                aria-label={visible ? 'Hide password' : 'Show password'}
                title={visible ? 'Hide password' : 'Show password'}
                onClick={() => setVisible(value => !value)}
            >
                <Icon strokeWidth={1.85} size={18} />
            </button>
        </div>
    );
}
