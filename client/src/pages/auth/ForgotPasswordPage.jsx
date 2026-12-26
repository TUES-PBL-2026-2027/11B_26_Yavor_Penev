import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useLocation, useNavigate } from 'react-router';
import { authService } from '../../services/authService.js';
import Button from '../../components/ui/Button.jsx';
import Field from '../../components/ui/Field.jsx';
import Alert from '../../components/ui/Alert.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from './AuthPage.module.css';

export default function ForgotPasswordPage() {
    const location = useLocation();
    const navigate = useNavigate();
    const [error, setError] = useState(null);
    const {
        register,
        handleSubmit,
        formState: { errors, isSubmitting }
    } = useForm({ defaultValues: { email: location.state?.email || '' } });
    async function submit({ email }) {
        setError(null);
        try {
            await authService.forgotPassword(email);
            navigate('/reset-password', { state: { ...location.state, email } });
        } catch (failure) {
            setError(failure);
        }
    }
    return (
        <section className={styles.card}>
            <div className={styles.heading}>
                <h1>Forgot password?</h1>
                <p>Request a password reset code by email.</p>
            </div>
            <form className={ui.form} onSubmit={handleSubmit(submit)} noValidate>
                <Alert error={error} />
                <Field label="Email" htmlFor="forgot-email" error={errors.email?.message || error?.fieldErrors?.email}>
                    <input
                        id="forgot-email"
                        type="email"
                        autoComplete="email"
                        placeholder="you@example.com"
                        {...register('email', {
                            required: 'Enter your email.',
                            pattern: { value: /^\S+@\S+\.\S+$/, message: 'Enter a valid email address.' }
                        })}
                    />
                </Field>
                <Button type="submit" busy={isSubmitting}>
                    Send reset code
                </Button>
            </form>
            <div className={styles.footer}>
                <Link to="/login" state={location.state}>
                    Back to sign in
                </Link>
            </div>
        </section>
    );
}
