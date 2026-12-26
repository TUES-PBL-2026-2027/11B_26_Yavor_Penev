import { useToast } from '../../hooks/useToast.js';
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pencil, Trash2 } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth.js';
import { taskService } from '../../services/taskService.js';
import { teamService } from '../../services/teamService.js';
import { canManageTasks, canMoveTask, canChangeTaskStatus } from '../../utils/permissions.js';
import { formatDate, formatTime, fullName, label } from '../../utils/format.js';
import Modal from '../ui/Modal.jsx';
import Badge from '../ui/Badge.jsx';
import Button from '../ui/Button.jsx';
import Field from '../ui/Field.jsx';
import Alert from '../ui/Alert.jsx';
import { LoadingState, ErrorState } from '../ui/State.jsx';
import TaskForm from './TaskForm.jsx';
import ui from '../ui/ui.module.css';
import styles from '../../pages/Page.module.css';
import taskStyles from './Task.module.css';

export default function TaskDetailsDialog({ teamId, taskId, onClose }) {
    const { user } = useAuth();
    const queryClient = useQueryClient();
    const notify = useToast();
    const [success, setSuccess] = useState('');
    const [editing, setEditing] = useState(false);
    const [deleting, setDeleting] = useState(false);
    const task = useQuery({
        queryKey: ['task', teamId, taskId],
        queryFn: ({ signal }) => taskService.get(teamId, taskId, signal)
    });
    const team = useQuery({ queryKey: ['team', teamId], queryFn: ({ signal }) => teamService.get(teamId, signal) });
    const members = useQuery({
        queryKey: ['members', teamId],
        queryFn: ({ signal }) => teamService.members(teamId, signal)
    });
    const kanban = useQuery({
        queryKey: ['kanban', teamId],
        queryFn: ({ signal }) => taskService.kanban(teamId, signal)
    });
    const modify = useMutation({
        onMutate: () => setSuccess(''),
        mutationFn: ({ action, body }) => {
            if (action === 'update') return taskService.update(teamId, taskId, body);
            if (action === 'assign')
                return body ? taskService.assign(teamId, taskId, body) : taskService.unassign(teamId, taskId);
            if (action === 'status')
                return body === 'APPROVED'
                    ? taskService.approve(teamId, taskId)
                    : taskService.status(teamId, taskId, body);
            return taskService.remove(teamId, taskId);
        },
        onSuccess: async (data, { action, body }) => {
            const message = action === 'delete' ? 'Task deleted successfully.' : action === 'assign' ? (body ? 'Task assigned.' : 'Task unassigned.') : action === 'status' ? (body === 'APPROVED' ? 'Task approved.' : 'Task status updated.') : 'Task updated successfully.';
            if (action === 'delete') notify(message);
            else { setSuccess(message); notify(message); }
            if (data) queryClient.setQueryData(['task', teamId, taskId], data);
            await queryClient.invalidateQueries({ queryKey: ['tasks'] });
            if (action === 'delete') {
                queryClient.removeQueries({ queryKey: ['task', teamId, taskId] });
                onClose();
            } else {
                await queryClient.invalidateQueries({ queryKey: ['task', teamId, taskId] });
                setEditing(false);
            }
        }
    });
    const failure = [task, team, members, kanban].find(query => query.isError);
    const waiting = [task, team, members, kanban].some(query => query.isPending);
    const role = team.data?.role;
    const current = task.data;
    const enabled = kanban.data?.enabledStatuses || [];
    return (
        <Modal title={editing ? 'Edit task' : deleting ? 'Delete task?' : 'Task details'} wide onClose={onClose} busy={modify.isPending}>
            {waiting ? (
                <LoadingState />
            ) : failure ? (
                <ErrorState error={failure.error} retry={failure.refetch} />
            ) : deleting ? (
                <div className={ui.form}>
                    <p>Delete “{current.title}” permanently?</p>
                    <Alert error={modify.error} />
                    <div className={ui.formActions}>
                        <Button variant="secondary" onClick={() => setDeleting(false)} disabled={modify.isPending}>
                            Cancel
                        </Button>
                        <Button
                            variant="danger"
                            busy={modify.isPending}
                            onClick={() => modify.mutate({ action: 'delete' })}
                        >
                            Delete task
                        </Button>
                    </div>
                </div>
            ) : editing ? (
                <TaskForm
                    task={current}
                    members={members.data}
                    onSubmit={body => modify.mutate({ action: 'update', body })}
                    onCancel={() => {
                        modify.reset();
                        setEditing(false);
                    }}
                    busy={modify.isPending}
                    error={modify.error}
                />
            ) : (
                <div className={styles.stack}>
                    <div className={styles.row}>
                        <div className={styles.grow}>
                            <h2 style={{ overflowWrap: 'anywhere' }}>{current.title}</h2>
                            <p className={styles.muted}>{team.data.name}</p>
                        </div>
                        <Badge value={current.status} />
                        <Badge value={current.priority} />
                        {current.overdue && <Badge value="OVERDUE" />}
                    </div>
                    <Alert error={modify.error} />
                    {success && <Alert type="success">{success}</Alert>}
                    <p className={styles.detailText}>{current.description || 'No description'}</p>
                    <dl className={styles.meta}>
                        <div>
                            <dt>Created by</dt>
                            <dd>{current.createdByName || '—'}</dd>
                        </div>
                        <div>
                            <dt>Created</dt>
                            <dd>{formatDate(current.createdAt)}</dd>
                        </div>
                        <div>
                            <dt>Assignee</dt>
                            <dd>{current.assigneeName || 'Unassigned'}</dd>
                        </div>
                        <div>
                            <dt>Deadline</dt>
                            <dd>
                                {formatDate(current.dueAt)} {current.dueAt && formatTime(current.dueAt)}
                            </dd>
                        </div>
                    </dl>
                    {canManageTasks(role) && (
                        <Field label="Assignee" htmlFor="details-assignee" error={modify.error?.fieldErrors?.assigneeUserId}>
                            <select
                                id="details-assignee"
                                disabled={modify.isPending}
                                value={current.assigneeUserId || ''}
                                onChange={event => modify.mutate({ action: 'assign', body: event.target.value })}
                            >
                                <option value="">Unassigned</option>
                                {members.data.map(member => (
                                    <option key={member.userId} value={member.userId}>
                                        {fullName(member)}
                                    </option>
                                ))}
                            </select>
                        </Field>
                    )}
                    {canChangeTaskStatus(role, current, user.userId) && (
                        <Field
                            label="Status"
                            htmlFor="details-status"
                            error={modify.error?.fieldErrors?.status}
                            hint={
                                enabled.includes('APPROVED') && current.status !== 'APPROVED'
                                    ? 'Completion requires approval.'
                                    : undefined
                            }
                        >
                            <select
                                id="details-status"
                                value={current.status}
                                disabled={modify.isPending}
                                onChange={event => modify.mutate({ action: 'status', body: event.target.value })}
                            >
                                {enabled.map(status => (
                                    <option
                                        key={status}
                                        value={status}
                                        disabled={!canMoveTask(role, current, user.userId, status, enabled)}
                                    >
                                        {label(status)}
                                    </option>
                                ))}
                            </select>
                        </Field>
                    )}
                    <div className={taskStyles.detailActions}>
                        {canManageTasks(role) && (
                            <>
                                <Button
                                    variant="secondary"
                                    onClick={() => {
                                        modify.reset();
                                        setEditing(true);
                                    }}
                                    disabled={modify.isPending}
                                >
                                    <Pencil strokeWidth={1.85} size={17} /> Edit task
                                </Button>
                                {canMoveTask(role, current, user.userId, 'APPROVED', enabled) &&
                                    current.status === 'IN_REVIEW' && (
                                        <Button
                                            busy={modify.isPending}
                                            onClick={() => modify.mutate({ action: 'status', body: 'APPROVED' })}
                                        >
                                            Approve task
                                        </Button>
                                    )}
                                <Button
                                    variant="ghost"
                                    onClick={() => {
                                        modify.reset();
                                        setDeleting(true);
                                    }}
                                    disabled={modify.isPending}
                                >
                                    <Trash2 strokeWidth={1.85} size={17} /> Delete
                                </Button>
                            </>
                        )}
                    </div>
                </div>
            )}
        </Modal>
    );
}
