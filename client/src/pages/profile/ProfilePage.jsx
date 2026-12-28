import { useToast } from '../../hooks/useToast.js';
import { useRef, useState } from 'react';
import { useForm } from 'react-hook-form';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Camera, Trash2 } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth.js';
import { profileService } from '../../services/profileService.js';
import { fullName } from '../../utils/format.js';
import PageHeader from '../../components/ui/PageHeader.jsx';
import Avatar from '../../components/ui/Avatar.jsx';
import Button from '../../components/ui/Button.jsx';
import Field from '../../components/ui/Field.jsx';
import Alert from '../../components/ui/Alert.jsx';
import Badge from '../../components/ui/Badge.jsx';
import { LoadingState, ErrorState } from '../../components/ui/State.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from '../Page.module.css';

export default function ProfilePage() {
    const { user, refreshProfile } = useAuth();
    const queryClient = useQueryClient();
    const notify = useToast();
    const fileRef = useRef(null);
    const [fileError, setFileError] = useState(null);
    const {
        register,
        handleSubmit,
        reset,
        formState: { errors, isDirty }
    } = useForm({ defaultValues: { firstName: user.firstName, lastName: user.lastName } });
    const update = useMutation({
        mutationFn: profileService.update,
        onSuccess: async profile => {
            notify('Profile updated successfully.');
            await refreshProfile();
            reset({ firstName: profile.firstName, lastName: profile.lastName });
            queryClient.invalidateQueries({ queryKey: ['members'] });
        }
    });
    const picture = useMutation({
        mutationFn: file => (file ? profileService.uploadAvatar(file) : profileService.removeAvatar()),
        onSuccess: async (_, file) => {
            notify(file ? 'Profile picture updated.' : 'Profile picture removed.');
            await refreshProfile();
            await queryClient.invalidateQueries({ queryKey: ['avatar'] });
            await queryClient.invalidateQueries({ queryKey: ['members'] });
        }
    });
    const prefs = useQuery({
        queryKey: ['notification-preferences'],
        queryFn: ({ signal }) => profileService.preferences(signal)
    });
    const updatePrefs = useMutation({
        mutationFn: profileService.updatePreferences,
        onSuccess: data => {
            queryClient.setQueryData(['notification-preferences'], data);
            notify('Notification preferences saved.');
        }
    });

    function saveNames(data) {
        if (update.isPending) return;
        const changes = {};
        if (data.firstName.trim() !== user.firstName) changes.firstName = data.firstName.trim();
        if (data.lastName.trim() !== user.lastName) changes.lastName = data.lastName.trim();
        if (Object.keys(changes).length) update.mutate(changes);
        else reset(data);
    }
    function uploadFile(event) {
        const file = event.target.files?.[0];
        event.target.value = '';
        if (!file) return;
        setFileError(null);
        if (!['image/png', 'image/jpeg'].includes(file.type)) {
            setFileError(new Error('Choose a PNG or JPEG image.'));
            return;
        }
        picture.mutate(file);
    }
    return (
        <>
            <PageHeader title="Profile & settings" />
            <div className={styles.profileGrid}>
                <section className={`${ui.card} ${styles.profilePicture}`}>
                    <header className={styles.sectionHeader}>
                        <h2>Profile picture</h2>
                    </header>
                    <div className={styles.sectionBody}>
                        <div className={styles.profileHead}>
                            <Avatar name={fullName(user)} url={user.avatarUrl} large />
                            <div>
                                <h2>{fullName(user)}</h2>
                                <p className={styles.muted}>{user.email}</p>
                                <div className={styles.row} style={{ marginTop: 8 }}>
                                    <Badge value={user.systemRole} />
                                    {user.emailVerified && <Badge value="ACCEPTED">Verified email</Badge>}
                                </div>
                            </div>
                        </div>
                        <Alert error={fileError || picture.error} />
                        <div className={styles.profileActions}>
                            <input
                                ref={fileRef}
                                type="file"
                                accept="image/png,image/jpeg"
                                hidden
                                onChange={uploadFile}
                            />
                            <Button
                                variant="secondary"
                                busy={picture.isPending}
                                onClick={() => fileRef.current.click()}
                            >
                                <Camera strokeWidth={1.85} size={17} /> {user.customAvatar ? 'Change picture' : 'Upload picture'}
                            </Button>
                            {user.customAvatar && (
                                <Button
                                    variant="ghost"
                                    disabled={picture.isPending}
                                    onClick={() => picture.mutate(null)}
                                >
                                    <Trash2 strokeWidth={1.85} size={16} /> Remove picture
                                </Button>
                            )}
                        </div>
                    </div>
                </section>
                <section className={`${ui.card} ${styles.profileInformation}`}>
                    <header className={styles.sectionHeader}>
                        <h2>Personal information</h2>
                    </header>
                    <div className={styles.sectionBody}>
                        <form className={`${ui.form} ${styles.formMax}`} onSubmit={handleSubmit(saveNames)} noValidate>
                            <Alert error={update.error} />
                            <div className={ui.formRow}>
                                <Field
                                    label="First name"
                                    htmlFor="profile-first"
                                    error={errors.firstName?.message || update.error?.fieldErrors?.firstName}
                                >
                                    <input
                                        id="profile-first"
                                        {...register('firstName', {
                                            required: 'First name is required.',
                                            maxLength: 100,
                                            validate: v => Boolean(v.trim()) || 'First name is required.'
                                        })}
                                    />
                                </Field>
                                <Field
                                    label="Last name"
                                    htmlFor="profile-last"
                                    error={errors.lastName?.message || update.error?.fieldErrors?.lastName}
                                >
                                    <input
                                        id="profile-last"
                                        {...register('lastName', {
                                            required: 'Last name is required.',
                                            maxLength: 100,
                                            validate: v => Boolean(v.trim()) || 'Last name is required.'
                                        })}
                                    />
                                </Field>
                            </div>
                            <Field label="Email" htmlFor="profile-email">
                                <input id="profile-email" value={user.email} readOnly />
                            </Field>
                            <div>
                                <Button type="submit" disabled={!isDirty} busy={update.isPending}>
                                    Save changes
                                </Button>
                            </div>
                        </form>
                    </div>
                </section>
                <section className={`${ui.card} ${styles.profilePreferences}`}>
                    <header className={styles.sectionHeader}>
                        <h2>Email notifications</h2>
                    </header>
                    <div className={styles.sectionBody}>
                        {prefs.isPending ? (
                            <LoadingState />
                        ) : prefs.isError ? (
                            <ErrorState error={prefs.error} retry={prefs.refetch} />
                        ) : (
                            <>
                                <Alert error={updatePrefs.error} />
                                {[
                                    {
                                        key: 'taskAssignmentEnabled',
                                        title: 'Task assignments',
                                        description: 'Receive an email when a task is assigned to you.'
                                    },
                                    {
                                        key: 'deadlineReminderEnabled',
                                        title: 'Deadline reminders',
                                        description: 'Receive reminders about task deadlines.'
                                    }
                                ].map(item => (
                                    <label key={item.key} className={styles.toggleRow}>
                                        <div>
                                            <h3>{item.title}</h3>
                                            <span className={styles.muted}>{item.description}</span>
                                        </div>
                                        <input
                                            className={styles.switch}
                                            type="checkbox"
                                            checked={prefs.data[item.key]}
                                            disabled={updatePrefs.isPending}
                                            onChange={event => updatePrefs.mutate({ [item.key]: event.target.checked })}
                                        />
                                    </label>
                                ))}
                            </>
                        )}
                    </div>
                </section>
            </div>
        </>
    );
}
