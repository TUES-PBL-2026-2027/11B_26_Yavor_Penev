import { useQuery } from '@tanstack/react-query';
import { CalendarClock, CheckCircle2, ClipboardList, Users } from 'lucide-react';
import { taskService } from '../../services/taskService.js';
import { label } from '../../utils/format.js';
import { statusColors, summarizeStatistics } from '../../utils/taskVisuals.js';
import { EmptyState, ErrorState, LoadingState } from '../ui/State.jsx';
import ui from '../ui/ui.module.css';
import page from '../../pages/Page.module.css';
import styles from './TeamStatistics.module.css';

function Distribution({ statuses, total }) {
    const segments = statuses.map((item, index) => ({
        ...item, start: statuses.slice(0, index).reduce((sum, previous) => sum + previous.count, 0)
    }));
    return <section className={`${ui.card} ${styles.chart}`}>
        <h2>Task distribution</h2>
        <div className={styles.distribution}>
            <svg viewBox="0 0 160 160" className={styles.donut} role="img" aria-label={`${total} tasks. ${statuses.map(item => `${label(item.status)}: ${item.count}`).join(', ')}`}>
                <circle cx="80" cy="80" r="60" fill="none" stroke="var(--color-neutral-soft)" strokeWidth="20" />
                {segments.filter(item => item.count > 0).map(item => <circle key={item.status} cx="80" cy="80" r="60" fill="none" stroke={statusColors[item.status]} strokeWidth="20" pathLength={total} strokeDasharray={`${item.count} ${total - item.count}`} strokeDashoffset={-item.start} transform="rotate(-90 80 80)"><title>{label(item.status)}: {item.count}</title></circle>)}
                <text x="80" y="78" textAnchor="middle" className={styles.total}>{total}</text>
                <text x="80" y="96" textAnchor="middle" className={styles.caption}>Tasks</text>
            </svg>
            <ul className={styles.legend}>{statuses.map(item => <li key={item.status}><span className={styles.dot} style={{ backgroundColor: statusColors[item.status] }} /><span>{label(item.status)}</span><strong>{item.count}</strong></li>)}</ul>
        </div>
    </section>;
}

function Workload({ workload }) {
    const max = Math.max(1, ...workload.map(person => person.done + person.remaining));
    return <section className={`${ui.card} ${styles.chart}`}>
        <h2>Team workload</h2>
        <div className={styles.workloadLegend}><span><i className={styles.done} /> Completed</span><span><i className={styles.remaining} /> Remaining</span></div>
        <ul className={styles.workload}>{workload.map(person => <li key={person.id ?? 'unassigned'}>
            <div className={styles.workloadLabel}><span>{person.name}</span><strong>{person.done + person.remaining}</strong></div>
            <div className={styles.track} role="img" aria-label={`${person.name}: ${person.done} completed, ${person.remaining} remaining`} title={`${person.done} completed · ${person.remaining} remaining`}>
                <span className={styles.done} style={{ width: `${person.done / max * 100}%` }} />
                <span className={styles.remaining} style={{ width: `${person.remaining / max * 100}%` }} />
            </div>
            <small>{person.done} completed · {person.remaining} remaining</small>
        </li>)}</ul>
    </section>;
}

export default function TeamStatistics({ teamId, members }) {
    const statistics = useQuery({ queryKey: ['tasks', teamId, 'statistics'], queryFn: ({ signal }) => taskService.statistics(teamId, signal), refetchInterval: 30000 });
    const kanban = useQuery({ queryKey: ['kanban', teamId], queryFn: ({ signal }) => taskService.kanban(teamId, signal), refetchInterval: 30000 });
    const failure = [statistics, kanban, members].find(query => query.isError);
    if (failure) return <ErrorState error={failure.error} retry={failure.refetch} />;
    if ([statistics, kanban, members].some(query => query.isPending)) return <LoadingState text="Loading team statistics…" />;
    const { total, completed, overdue } = statistics.data;
    const progress = total ? completed / total : 0;
    const { statuses, workload } = summarizeStatistics(statistics.data, members.data, kanban.data.enabledStatuses);
    const cards = [
        { name: 'Members', value: members.data.length, Icon: Users },
        { name: 'Total tasks', value: total, Icon: ClipboardList },
        { name: 'Completed tasks', value: completed, Icon: CheckCircle2, tone: page.successIcon },
        { name: 'Overdue tasks', value: overdue, Icon: CalendarClock, tone: overdue ? page.dangerIcon : page.neutralIcon }
    ];
    return <>
        <div className={page.stats}>{cards.map(({ name, value, Icon, tone }) => <div key={name} className={`${ui.card} ${page.stat}`}>
            <div className={page.statTop}>{name}<span className={`${page.statIcon} ${tone || ''}`}><Icon strokeWidth={1.85} size={24} aria-hidden="true" /></span></div>
            <div className={`${page.statValue} ${name === 'Overdue tasks' && overdue ? styles.urgent : ''}`}>{value}</div>
        </div>)}</div>
        <section className={`${ui.card} ${page.completion}`}>
            <div className={page.completionHeader}><h2>Team progress</h2><strong>{Math.round(progress * 100)}%</strong></div>
            <progress className={page.completionProgress} value={progress} max={1} aria-label="Team task completion" />
            <p className={page.muted}>{completed} of {total} tasks completed</p>
        </section>
        {total ? <div className={styles.charts}><Distribution statuses={statuses} total={total} /><Workload workload={workload} /></div> : <section className={ui.card}><EmptyState title="No tasks to analyze yet" description="Charts will appear when the team has tasks." icon={ClipboardList} /></section>}
    </>;
}
