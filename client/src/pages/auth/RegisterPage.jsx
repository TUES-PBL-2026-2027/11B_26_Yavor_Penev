import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useLocation, useNavigate } from 'react-router';
import { ArrowRight } from 'lucide-react';
import { authService } from '../../services/authService.js';
import Button from '../../components/ui/Button.jsx';
import Field from '../../components/ui/Field.jsx';
import Alert from '../../components/ui/Alert.jsx';
import PasswordInput from '../../components/auth/PasswordInput.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from './AuthPage.module.css';

export default function RegisterPage() {
    const location = useLocation();
    const navigate = useNavigate();
    const [error, setError] = useState(null);
    const {
        register,
        handleSubmit,
        getValues,
        formState: { errors, isSubmitting }
    } = useForm();
    async function submit({ firstName, lastName, email, password }) {
        setError(null);
        try {
            await authService.register({ firstName: firstName.trim(), lastName: lastName.trim(), email, password });
            navigate('/verify-email', { state: { ...location.state, email, registered: true } });
        } catch (failure) {
            setError(failure);
        }
    }
    return (
        <section className={`${styles.card} ${styles.wide}`}>
            <div className={styles.heading}>
                <h1>Create an account</h1>
                <p>Get started with your team workspace.</p>
            </div>
            <form className={ui.form} onSubmit={handleSubmit(submit)} noValidate>
                <Alert error={error} />
                <div className={ui.formRow}>
                    <Field
                        label="First name"
                        htmlFor="first-name"
                        error={errors.firstName?.message || error?.fieldErrors?.firstName}
                    >
                        <input
                            id="first-name"
                            autoComplete="given-name"
                            placeholder="Alex"
                            {...register('firstName', {
                                required: 'Enter your first name.',
                                maxLength: 100,
                                validate: value => Boolean(value.trim()) || 'Enter your first name.'
                            })}
                        />
                    </Field>
                    <Field
                        label="Last name"
                        htmlFor="last-name"
                        error={errors.lastName?.message || error?.fieldErrors?.lastName}
                    >
                        <input
                            id="last-name"
                            autoComplete="family-name"
                            placeholder="Morgan"
                            {...register('lastName', {
                                required: 'Enter your last name.',
                                maxLength: 100,
                                validate: value => Boolean(value.trim()) || 'Enter your last name.'
                            })}
                        />
                    </Field>
                </div>
                <Field
                    label="Email"
                    htmlFor="register-email"
                    error={errors.email?.message || error?.fieldErrors?.email}
                >
                    <input
                        id="register-email"
                        type="email"
                        autoComplete="email"
                        placeholder="you@example.com"
                        {...register('email', {
                            required: 'Enter your email.',
                            pattern: { value: /^\S+@\S+\.\S+$/, message: 'Enter a valid email address.' },
                            maxLength: 254
                        })}
                    />
                </Field>
                <Field
                    label="Password"
                    htmlFor="register-password"
                    hint="At least 8 characters."
                    error={errors.password?.message || error?.fieldErrors?.password}
                >
                    <PasswordInput
                        id="register-password"
                        autoComplete="new-password"
                        {...register('password', {
                            required: 'Enter a password.',
                            minLength: { value: 8, message: 'Use at least 8 characters.' },
                            validate: value => new TextEncoder().encode(value).length <= 72 || 'Password is too long.'
                        })}
                    />
                </Field>
                <Field label="Confirm password" htmlFor="confirm-password" error={errors.confirmPassword?.message}>
                    <PasswordInput
                        id="confirm-password"
                        autoComplete="new-password"
                        {...register('confirmPassword', {
                            required: 'Confirm your password.',
                            validate: value => value === getValues('password') || 'Passwords must match.'
                        })}
                    />
                </Field>
                <Button type="submit" busy={isSubmitting} className={styles.submit}>
                    Create account <ArrowRight strokeWidth={1.85} size={17} />
                </Button>
            </form>
            <div className={styles.footer}>
                Already have an account?{' '}
                <Link to="/login" state={location.state}>
                    Sign in
                </Link>
            </div>
        </section>
    );
}
