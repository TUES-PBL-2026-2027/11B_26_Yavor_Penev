import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useLocation, useNavigate } from 'react-router';
import { useMutation } from '@tanstack/react-query';
import { authService } from '../../services/authService.js';
import Button from '../../components/ui/Button.jsx';
import Field from '../../components/ui/Field.jsx';
import Alert from '../../components/ui/Alert.jsx';
import PasswordInput from '../../components/auth/PasswordInput.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from './AuthPage.module.css';

export default function ResetPasswordPage() {
    const location = useLocation();
    const navigate = useNavigate();
    const [error, setError] = useState(null);
    const {
        register,
        handleSubmit,
        trigger,
        getValues,
        formState: { errors, isSubmitting }
    } = useForm({ defaultValues: { email: location.state?.email || '' } });
    const resend = useMutation({ mutationFn: authService.forgotPassword });
    async function submit(data) {
        setError(null);
        try {
            await authService.resetPassword(data);
            navigate('/login', { state: { ...location.state, email: data.email, reset: true }, replace: true });
        } catch (failure) {
            setError(failure);
        }
    }
    return (
        <section className={styles.card}>
            <div className={styles.heading}>
                <h1>Reset password</h1>
                <p>Enter the code from your email and choose a new password.</p>
            </div>
            <form className={ui.form} onSubmit={handleSubmit(submit)} noValidate>
                <Alert error={error || resend.error} />
                {resend.isSuccess && (
                    <Alert type="success">If your email is eligible, a new code has been requested.</Alert>
                )}
                <Field label="Email" htmlFor="reset-email" error={errors.email?.message || error?.fieldErrors?.email}>
                    <input
                        id="reset-email"
                        type="email"
                        autoComplete="email"
                        {...register('email', {
                            required: 'Enter your email.',
                            pattern: { value: /^\S+@\S+\.\S+$/, message: 'Enter a valid email address.' }
                        })}
                    />
                </Field>
                <Field label="Reset code" htmlFor="reset-code" error={errors.code?.message || error?.fieldErrors?.code}>
                    <input
                        className={styles.code}
                        id="reset-code"
                        inputMode="numeric"
                        autoComplete="one-time-code"
                        maxLength={6}
                        placeholder="000000"
                        {...register('code', {
                            required: 'Enter your code.',
                            pattern: { value: /^\d{6}$/, message: 'Enter six digits.' }
                        })}
                    />
                </Field>
                <Field label="New password" htmlFor="new-password" error={errors.newPassword?.message || error?.fieldErrors?.newPassword}>
                    <PasswordInput
                        id="new-password"
                        autoComplete="new-password"
                        {...register('newPassword', {
                            required: 'Enter a new password.',
                            minLength: { value: 8, message: 'Use at least 8 characters.' },
                            validate: value => new TextEncoder().encode(value).length <= 72 || 'Password is too long.'
                        })}
                    />
                </Field>
                <Field label="Confirm password" htmlFor="reset-confirm" error={errors.confirmPassword?.message}>
                    <PasswordInput
                        id="reset-confirm"
                        autoComplete="new-password"
                        {...register('confirmPassword', {
                            required: 'Confirm your password.',
                            validate: value => value === getValues('newPassword') || 'Passwords must match.'
                        })}
                    />
                </Field>
                <Button type="submit" busy={isSubmitting}>
                    Reset password
                </Button>
                <Button
                    variant="secondary"
                    onClick={async () => {
                        if (await trigger('email')) resend.mutate(getValues('email'));
                    }}
                    busy={resend.isPending}
                >
                    Resend code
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
