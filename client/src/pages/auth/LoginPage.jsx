import { useState } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { Link, useLocation, useNavigate } from 'react-router';
import { ArrowRight } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth.js';
import Button from '../../components/ui/Button.jsx';
import Field from '../../components/ui/Field.jsx';
import Alert from '../../components/ui/Alert.jsx';
import PasswordInput from '../../components/auth/PasswordInput.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from './AuthPage.module.css';

export default function LoginPage() {
    const { login, connectionError } = useAuth();
    const navigate = useNavigate();
    const location = useLocation();
    const [error, setError] = useState(null);
    const {
        register,
        handleSubmit,
        control,
        formState: { errors, isSubmitting }
    } = useForm({ defaultValues: { email: location.state?.email || '', password: '' } });
    const email = useWatch({ control, name: 'email' });

    async function submit(credentials) {
        setError(null);
        try {
            await login(credentials);
            navigate(location.state?.returnTo || '/', { replace: true });
        } catch (failure) {
            if (failure.status === 403 && failure.message === 'Email is not verified') {
                navigate('/verify-email', { state: { ...location.state, email: credentials.email } });
                return;
            }
            setError(failure);
        }
    }

    return (
        <section className={styles.card}>
            <div className={styles.heading}>
                <h1>Sign in</h1>
                <p>Access your teams and tasks.</p>
            </div>
            <form className={ui.form} onSubmit={handleSubmit(submit)} noValidate>
                {location.state?.verified && <Alert type="success">Email verified. You can now sign in.</Alert>}
                {location.state?.reset && (
                    <Alert type="success">Password updated. Sign in with your new password.</Alert>
                )}
                <Alert error={error}>{connectionError && 'Unable to reach the server. Check your connection.'}</Alert>
                <Field label="Email" htmlFor="login-email" error={errors.email?.message || error?.fieldErrors?.email}>
                    <input
                        id="login-email"
                        type="email"
                        autoComplete="email"
                        placeholder="you@example.com"
                        {...register('email', {
                            required: 'Enter your email.',
                            pattern: { value: /^\S+@\S+\.\S+$/, message: 'Enter a valid email address.' }
                        })}
                    />
                </Field>
                <Field label="Password" htmlFor="login-password" error={errors.password?.message || error?.fieldErrors?.password}>
                    <PasswordInput
                        id="login-password"
                        autoComplete="current-password"
                        placeholder="Enter password"
                        {...register('password', { required: 'Enter your password.' })}
                    />
                </Field>
                <div className={styles.row}>
                    <Link to="/forgot-password" state={{ ...location.state, email }}>
                        Forgot password?
                    </Link>
                </div>
                <Button className={styles.submit} type="submit" busy={isSubmitting}>
                    Sign in <ArrowRight strokeWidth={1.85} size={17} />
                </Button>
            </form>
            <div className={styles.footer}>
                New to TMS?{' '}
                <Link to="/register" state={location.state}>
                    Create an account
                </Link>
            </div>
        </section>
    );
}
