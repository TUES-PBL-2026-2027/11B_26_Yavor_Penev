import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useLocation, useNavigate } from 'react-router';
import { useMutation } from '@tanstack/react-query';
import { MailCheck } from 'lucide-react';
import { authService } from '../../services/authService.js';
import Button from '../../components/ui/Button.jsx';
import Field from '../../components/ui/Field.jsx';
import Alert from '../../components/ui/Alert.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from './AuthPage.module.css';

export default function VerifyEmailPage() {
    const location = useLocation();
    const navigate = useNavigate();
    const [error, setError] = useState(null);
    const {
        register,
        handleSubmit,
        getValues,
        trigger,
        formState: { errors, isSubmitting }
    } = useForm({ defaultValues: { email: location.state?.email || '', code: '' } });
    const resend = useMutation({ mutationFn: authService.resendCode });
    async function submit(data) {
        setError(null);
        try {
            await authService.verifyEmail(data);
            navigate('/login', { state: { ...location.state, email: data.email, verified: true }, replace: true });
        } catch (failure) {
            setError(failure);
        }
    }
    async function resendCode() {
        if (await trigger('email')) resend.mutate(getValues('email'));
    }
    return (
        <section className={styles.card}>
            <div className={styles.heading}>
                <h1>Verify your email</h1>
                <p>Enter the six-digit code sent to your email address.</p>
            </div>
            <form className={ui.form} onSubmit={handleSubmit(submit)} noValidate>
                <Alert error={error || resend.error} />
                {resend.isSuccess && (
                    <Alert type="success">If the address is eligible, a new code has been requested.</Alert>
                )}
                <Field label="Email" htmlFor="verify-email" error={errors.email?.message || error?.fieldErrors?.email}>
                    <input
                        id="verify-email"
                        type="email"
                        autoComplete="email"
                        {...register('email', {
                            required: 'Enter your email.',
                            pattern: { value: /^\S+@\S+\.\S+$/, message: 'Enter a valid email address.' }
                        })}
                    />
                </Field>
                <Field label="Verification code" htmlFor="verification-code" error={errors.code?.message || error?.fieldErrors?.code}>
                    <input
                        id="verification-code"
                        className={styles.code}
                        inputMode="numeric"
                        autoComplete="one-time-code"
                        maxLength={6}
                        placeholder="000000"
                        {...register('code', {
                            required: 'Enter the verification code.',
                            pattern: { value: /^\d{6}$/, message: 'Enter six digits.' }
                        })}
                    />
                </Field>
                <Button type="submit" busy={isSubmitting}>
                    <MailCheck strokeWidth={1.85} size={18} /> Verify email
                </Button>
                <Button variant="secondary" busy={resend.isPending} onClick={resendCode}>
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
