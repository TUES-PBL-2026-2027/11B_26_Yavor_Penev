import { useToast } from '../../hooks/useToast.js';
import { useDeferredValue, useState } from 'react';
import { useOutletContext } from 'react-router';
import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { DragDropProvider, useDraggable, useDroppable } from '@dnd-kit/react';
import { CalendarDays, GripVertical, Plus, Search, Settings2, UserRound } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth.js';
import { taskService } from '../../services/taskService.js';
import { canChangeTaskStatus, canManageTasks, canMoveTask, isOwner } from '../../utils/permissions.js';
import { statusColors } from '../../utils/taskVisuals.js';
import { formatDate, label } from '../../utils/format.js';
import Badge from '../../components/ui/Badge.jsx';
import Button from '../../components/ui/Button.jsx';
import { LoadingState, ErrorState } from '../../components/ui/State.jsx';
import CreateTaskDialog from '../../components/task/CreateTaskDialog.jsx';
import TaskDetailsDialog from '../../components/task/TaskDetailsDialog.jsx';
import KanbanSettingsDialog from '../../components/task/KanbanSettingsDialog.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from '../Page.module.css';
import taskStyles from '../../components/task/Task.module.css';

function TaskCard({ task, draggable, onOpen }) {
    const { ref, handleRef, isDragging } = useDraggable({ id: task.taskId, data: { task }, disabled: !draggable });
    return (
        <article ref={ref} className={`${taskStyles.taskCard} ${isDragging ? taskStyles.dragging : ''} ${task.overdue ? taskStyles.overdueCard : ''}`}>
            <div className={taskStyles.taskCardTop}>
                <button className={ui.linkButton} onClick={onOpen}>
                    <h3>{task.title}</h3>
                </button>
                {draggable && (
                    <button
                        className={taskStyles.dragHandle}
                        ref={handleRef}
                        type="button"
                        title="Drag task"
                        aria-label={`Move ${task.title}`}
                    >
                        <GripVertical strokeWidth={1.85} size={18} />
                    </button>
                )}
            </div>
            {task.description && <p>{task.description}</p>}
            <div className={styles.row}>
                <Badge value={task.priority} />
                {task.overdue && <Badge value="OVERDUE" />}
            </div>
            <div className={taskStyles.cardFoot}>
                <span className={styles.row}>
                    <UserRound strokeWidth={1.85} size={15} />
                    {task.assigneeName || 'Unassigned'}
                </span>
                {task.dueAt && (
                    <span className={styles.row}>
                        <CalendarDays strokeWidth={1.85} size={15} />
                        {formatDate(task.dueAt)}
                    </span>
                )}
            </div>
        </article>
    );
}

function KanbanColumn({ team, status, filters, user, busy, onOpen }) {
    const { ref, isDropTarget } = useDroppable({ id: status });
    const result = useInfiniteQuery({
        queryKey: ['tasks', team.teamId, 'kanban', status, filters],
        initialPageParam: 0,
        queryFn: ({ pageParam, signal }) =>
            taskService.list(team.teamId, { ...filters, status, page: pageParam, size: 30 }, signal),
        getNextPageParam: last => (last.page + 1 < last.totalPages ? last.page + 1 : undefined)
    });
    const tasks = result.data?.pages.flatMap(page => page.items) || [];
    return (
        <section
            ref={ref}
            className={`${taskStyles.column} ${isDropTarget ? taskStyles.columnOver : ''}`}
            aria-label={`${label(status)} column`}
        >
            <div className={taskStyles.columnHead}>
                <h3><span className={taskStyles.statusDot} style={{ backgroundColor: statusColors[status] }} aria-hidden="true" />{label(status)}</h3>
                <span className={taskStyles.columnCount}>{result.data?.pages[0]?.totalElements ?? '—'}</span>
            </div>
            <div className={taskStyles.cards}>
                {result.isPending ? (
                    <LoadingState />
                ) : result.isError ? (
                    <ErrorState error={result.error} retry={result.refetch} />
                ) : tasks.length ? (
                    tasks.map(task => (
                        <TaskCard
                            key={task.taskId}
                            task={task}
                            draggable={!busy && canChangeTaskStatus(team.role, task, user.userId)}
                            onOpen={() => onOpen(task.taskId)}
                        />
                    ))
                ) : (
                    <div className={taskStyles.emptyColumn}>No tasks</div>
                )}
            </div>
            {result.hasNextPage && (
                <Button
                    className={taskStyles.loadMore}
                    variant="secondary"
                    small
                    busy={result.isFetchingNextPage}
                    onClick={() => result.fetchNextPage()}
                >
                    Load more
                </Button>
            )}
        </section>
    );
}

export default function KanbanPage() {
    const { team } = useOutletContext();
    const { user } = useAuth();
    const queryClient = useQueryClient();
    const notify = useToast();
    const [search, setSearch] = useState('');
    const [priority, setPriority] = useState('');
    const [configuring, setConfiguring] = useState(false);
    const [creating, setCreating] = useState(false);
    const [taskId, setTaskId] = useState(null);
    const deferredSearch = useDeferredValue(search);
    const configuration = useQuery({
        queryKey: ['kanban', team.teamId],
        queryFn: ({ signal }) => taskService.kanban(team.teamId, signal)
    });
    const move = useMutation({
        mutationFn: ({ task, status }) =>
            status === 'APPROVED'
                ? taskService.approve(team.teamId, task.taskId)
                : taskService.status(team.teamId, task.taskId, status),
        onSuccess: data => {
            notify(data.status === 'APPROVED' ? 'Task approved.' : 'Task status updated.');
            queryClient.setQueryData(['task', team.teamId, data.taskId], data);
            queryClient.invalidateQueries({ queryKey: ['tasks'] });
        },
        onError: error => notify(error.message || 'Unable to move task.', 'error')
    });
    const enabled = configuration.data?.enabledStatuses || [];
    function onDragEnd(event) {
        if (event.canceled) return;
        const { source, target } = event.operation;
        const task = source?.data?.task;
        const status = target?.id;
        if (!task || !status || task.status === status || move.isPending) return;
        if (!canMoveTask(team.role, task, user.userId, status, enabled)) {
            notify('This status transition is not permitted. Check the task approval requirements.', 'warning');
            return;
        }
        move.mutate({ task, status });
    }
    return (
        <div className={styles.stack}>
            <div className={styles.row}>
                <h2 className={styles.grow}>Kanban board</h2>
                {isOwner(team.role) && (
                    <Button variant="secondary" disabled={!configuration.data} onClick={() => setConfiguring(true)}>
                        <Settings2 strokeWidth={1.85} size={17} /> Configure
                    </Button>
                )}
                {canManageTasks(team.role) && (
                    <Button onClick={() => setCreating(true)}>
                        <Plus strokeWidth={1.85} size={18} /> New task
                    </Button>
                )}
            </div>
            <div className={`${ui.card} ${styles.toolbar}`}>
                <label className={styles.search}>
                    <Search strokeWidth={1.85} size={17} />
                    <input
                        aria-label="Search Kanban tasks"
                        placeholder="Search tasks"
                        maxLength={200}
                        value={search}
                        onChange={event => setSearch(event.target.value)}
                    />
                </label>
                <select
                    aria-label="Filter Kanban by priority"
                    className={styles.smallSelect}
                    value={priority}
                    onChange={event => setPriority(event.target.value)}
                >
                    <option value="">All priorities</option>
                    {['HIGH', 'MEDIUM', 'LOW'].map(item => (
                        <option value={item} key={item}>
                            {label(item)}
                        </option>
                    ))}
                </select>
            </div>
            {(search || priority) && <Button variant="secondary" onClick={() => { setSearch(''); setPriority(''); }}>Clear filters</Button>}
            {configuration.isPending ? (
                <LoadingState />
            ) : configuration.isError ? (
                <ErrorState error={configuration.error} retry={configuration.refetch} />
            ) : (
                <DragDropProvider onDragEnd={onDragEnd}>
                    <div className={taskStyles.board}>
                        {enabled.map(status => (
                            <KanbanColumn
                                key={status}
                                team={team}
                                status={status}
                                filters={{ search: deferredSearch, priority }}
                                user={user}
                                busy={move.isPending}
                                onOpen={setTaskId}
                            />
                        ))}
                    </div>
                </DragDropProvider>
            )}
            {configuring && configuration.data && (
                <KanbanSettingsDialog
                    teamId={team.teamId}
                    configuration={configuration.data}
                    onClose={() => setConfiguring(false)}
                />
            )}
            {creating && <CreateTaskDialog teamId={team.teamId} onClose={() => setCreating(false)} />}
            {taskId && <TaskDetailsDialog teamId={team.teamId} taskId={taskId} onClose={() => setTaskId(null)} />}
        </div>
    );
}
