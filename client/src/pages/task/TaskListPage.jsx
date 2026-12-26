import { useState } from 'react';
import { useOutletContext } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { ClipboardList, Plus } from 'lucide-react';
import { taskService } from '../../services/taskService.js';
import { teamService } from '../../services/teamService.js';
import { useTaskFilters } from '../../hooks/useTaskFilters.js';
import { canManageTasks } from '../../utils/permissions.js';
import { formatDate } from '../../utils/format.js';
import PageHeader from '../../components/ui/PageHeader.jsx';
import Button from '../../components/ui/Button.jsx';
import Badge from '../../components/ui/Badge.jsx';
import Pagination from '../../components/ui/Pagination.jsx';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/State.jsx';
import TaskFilters from '../../components/task/TaskFilters.jsx';
import CreateTaskDialog from '../../components/task/CreateTaskDialog.jsx';
import TaskDetailsDialog from '../../components/task/TaskDetailsDialog.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from '../Page.module.css';
import taskStyles from '../../components/task/Task.module.css';

function TaskList({ team, personal }) {
    const state = useTaskFilters(personal);
    const [create, setCreate] = useState(false);
    const { params, setParams, filters, setFilter } = state;
    const teams = useQuery({
        queryKey: ['teams'],
        enabled: personal,
        queryFn: ({ signal }) => teamService.list(signal)
    });
    const members = useQuery({
        queryKey: ['members', team?.teamId],
        enabled: Boolean(team),
        queryFn: ({ signal }) => teamService.members(team.teamId, signal)
    });
    const tasks = useQuery({
        queryKey: ['tasks', personal ? 'personal' : team.teamId, filters],
        queryFn: ({ signal }) =>
            personal ? taskService.personal(filters, signal) : taskService.list(team.teamId, filters, signal)
    });
    const activeId = params.get('task');
    const activeTeam = team?.teamId || params.get('taskTeam');
    function openTask(task) {
        setParams(previous => {
            const next = new URLSearchParams(previous);
            next.set('task', task.taskId);
            if (personal) next.set('taskTeam', task.teamId);
            return next;
        });
    }
    function closeTask() {
        setParams(previous => {
            const next = new URLSearchParams(previous);
            next.delete('task');
            next.delete('taskTeam');
            return next;
        });
    }
    const newTask =
        !personal && canManageTasks(team.role) ? (
            <Button onClick={() => setCreate(true)}>
                <Plus strokeWidth={1.85} size={18} /> New task
            </Button>
        ) : null;
    return (
        <>
            {personal ? (
                <PageHeader title="My tasks" description="Tasks assigned to you across your teams." />
            ) : (
                <div className={styles.row} style={{ marginBottom: 16 }}>
                    <h2 className={styles.grow}>Team tasks</h2>
                    {newTask}
                </div>
            )}
            <section className={ui.card}>
                <TaskFilters state={state} personal={personal} teams={teams.data || []} members={members.data || []} />
                {tasks.isPending ? (
                    <LoadingState />
                ) : tasks.isError ? (
                    <ErrorState error={tasks.error} retry={tasks.refetch} />
                ) : (
                    <>
                        {tasks.data.items.length === 0 ? (
                            <EmptyState
                                icon={ClipboardList}
                                title="No tasks found"
                                description="Try adjusting your filters or add a new task."
                                action={<div className={styles.row}><Button variant="secondary" onClick={state.clear}>Clear filters</Button>{newTask}</div>}
                            />
                        ) : (
                            <div className={ui.tableWrap}>
                                <table className={ui.table}>
                                    <thead>
                                        <tr>
                                            <th>Task</th>
                                            {personal && <th>Team</th>}
                                            <th>Status</th>
                                            <th>Priority</th>
                                            {!personal && <th>Assignee</th>}
                                            <th>Deadline</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {tasks.data.items.map(task => (
                                            <tr key={task.taskId}>
                                                <td className={taskStyles.taskTitle}>
                                                    <button className={ui.linkButton} onClick={() => openTask(task)}>
                                                        {task.title}
                                                    </button>
                                                    {task.overdue && <p className={styles.dangerText}>Overdue</p>}
                                                </td>
                                                {personal && (
                                                    <td>
                                                        {teams.data?.find(item => item.teamId === task.teamId)?.name ||
                                                            'Team'}
                                                    </td>
                                                )}
                                                <td>
                                                    <Badge value={task.status} />
                                                </td>
                                                <td>
                                                    <Badge value={task.priority} />
                                                </td>
                                                {!personal && (
                                                    <td>
                                                        {task.assigneeName || (
                                                            <span className={styles.muted}>Unassigned</span>
                                                        )}
                                                    </td>
                                                )}
                                                <td>{formatDate(task.dueAt)}</td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </table>
                            </div>
                        )}
                        <Pagination
                            page={tasks.data.page}
                            size={tasks.data.size}
                            totalPages={tasks.data.totalPages}
                            totalElements={tasks.data.totalElements}
                            onPageChange={page => setFilter('page', page)}
                        />
                    </>
                )}
            </section>
            {create && <CreateTaskDialog teamId={team.teamId} onClose={() => setCreate(false)} />}
            {activeId && activeTeam && <TaskDetailsDialog teamId={activeTeam} taskId={activeId} onClose={closeTask} />}
        </>
    );
}

export function TeamTasksPage() {
    const { team } = useOutletContext();
    return <TaskList team={team} personal={false} />;
}

export function PersonalTasksPage() {
    return <TaskList personal />;
}
