import { useForm } from 'react-hook-form';
import { dateTimeInput, dateTimeValue, fullName, label } from '../../utils/format.js';
import Button from '../ui/Button.jsx';
import Field from '../ui/Field.jsx';
import Alert from '../ui/Alert.jsx';
import ui from '../ui/ui.module.css';

export default function TaskForm({ task, members, onSubmit, onCancel, error, busy }) {
    const {
        register,
        handleSubmit,
        formState: { errors, isDirty }
    } = useForm({
        defaultValues: {
            title: task?.title || '',
            description: task?.description || '',
            priority: task?.priority || 'MEDIUM',
            dueAt: dateTimeInput(task?.dueAt),
            assigneeUserId: task?.assigneeUserId || ''
        }
    });
    function submit(data) {
        if (busy) return;
        const body = {};
        if (!task || data.title.trim() !== task.title) body.title = data.title.trim();
        if (!task || data.description.trim() !== (task.description || '')) body.description = data.description.trim();
        if (!task || data.priority !== task.priority) body.priority = data.priority;
        if (!task || data.dueAt !== dateTimeInput(task.dueAt)) {
            const dueAt = dateTimeValue(data.dueAt);
            if (dueAt) body.dueAt = dueAt;
            else if (task?.dueAt) body.clearDeadline = true;
        }
        if (!task && data.assigneeUserId) body.assigneeUserId = data.assigneeUserId;
        if (Object.keys(body).length) onSubmit(body);
    }
    return (
        <form className={ui.form} onSubmit={handleSubmit(submit)} noValidate>
            <Alert error={error} />
            <Field label="Task title" htmlFor="task-title" error={errors.title?.message || error?.fieldErrors?.title}>
                <input
                    id="task-title"
                    placeholder="What needs to be done?"
                    {...register('title', {
                        required: 'Enter a task title.',
                        maxLength: { value: 160, message: 'Maximum 160 characters.' },
                        validate: value => Boolean(value.trim()) || 'Enter a task title.'
                    })}
                />
            </Field>
            <Field label="Description" htmlFor="task-description" error={error?.fieldErrors?.description}>
                <textarea id="task-description" rows={4} placeholder="Task details" {...register('description')} />
            </Field>
            <div className={ui.formRow}>
                <Field label="Priority" htmlFor="task-priority" error={error?.fieldErrors?.priority}>
                    <select id="task-priority" {...register('priority')}>
                        {['LOW', 'MEDIUM', 'HIGH'].map(priority => (
                            <option value={priority} key={priority}>
                                {label(priority)}
                            </option>
                        ))}
                    </select>
                </Field>
                <Field label="Deadline" htmlFor="task-due" error={error?.fieldErrors?.dueAt || error?.fieldErrors?.clearDeadline}>
                    <input id="task-due" type="datetime-local" {...register('dueAt')} />
                </Field>
            </div>
            {!task && (
                <Field label="Assignee" htmlFor="task-assignee" error={error?.fieldErrors?.assigneeUserId}>
                    <select id="task-assignee" {...register('assigneeUserId')}>
                        <option value="">Unassigned</option>
                        {members.map(member => (
                            <option value={member.userId} key={member.userId}>
                                {fullName(member)}
                            </option>
                        ))}
                    </select>
                </Field>
            )}
            <div className={ui.formActions}>
                <Button variant="secondary" onClick={onCancel} disabled={busy}>
                    Cancel
                </Button>
                <Button type="submit" busy={busy} disabled={Boolean(task) && !isDirty}>
                    {task ? 'Save changes' : 'Create task'}
                </Button>
            </div>
        </form>
    );
}
