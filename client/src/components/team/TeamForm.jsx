import { useForm } from 'react-hook-form';
import Button from '../ui/Button.jsx';
import Field from '../ui/Field.jsx';
import Alert from '../ui/Alert.jsx';
import ui from '../ui/ui.module.css';

export default function TeamForm({ team, onSubmit, onCancel, busy, error }) {
    const {
        register,
        handleSubmit,
        formState: { errors }
    } = useForm({ defaultValues: { name: team?.name || '', description: team?.description || '' } });
    return (
        <form
            className={ui.form}
            onSubmit={handleSubmit(data => { if (!busy) onSubmit({ name: data.name.trim(), description: data.description.trim() }); })}
            noValidate
        >
            <Alert error={error} />
            <Field label="Team name" htmlFor="team-name" error={errors.name?.message || error?.fieldErrors?.name}>
                <input
                    id="team-name"
                    placeholder="e.g. Product team"
                    {...register('name', {
                        required: 'Enter a team name.',
                        maxLength: { value: 100, message: 'Maximum 100 characters.' },
                        validate: value => Boolean(value.trim()) || 'Enter a team name.'
                    })}
                />
            </Field>
            <Field label="Description" htmlFor="team-description" error={error?.fieldErrors?.description}>
                <textarea
                    id="team-description"
                    placeholder="What is this team working on?"
                    rows={3}
                    {...register('description')}
                />
            </Field>
            <div className={ui.formActions}>
                {onCancel && (
                    <Button variant="secondary" onClick={onCancel} disabled={busy}>
                        Cancel
                    </Button>
                )}
                <Button type="submit" busy={busy}>
                    {team ? 'Save changes' : 'Create team'}
                </Button>
            </div>
        </form>
    );
}
