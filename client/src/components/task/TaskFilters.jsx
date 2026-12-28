import { useState } from 'react';
import { ArrowDownUp, Filter, Search, X } from 'lucide-react';
import { label, fullName } from '../../utils/format.js';
import Button from '../ui/Button.jsx';
import styles from '../../pages/Page.module.css';
import taskStyles from './Task.module.css';

const allStatuses = ['TODO', 'IN_PROGRESS', 'IN_TESTS', 'IN_REVIEW', 'APPROVED', 'DONE'];

export default function TaskFilters({ state, members = [], teams = [], personal = false, statuses = allStatuses }) {
    const { filters, search, params, setFilter, clear } = state;
    const [advanced, setAdvanced] = useState(
        Boolean(filters.dueFrom || filters.dueTo || filters.overdue !== undefined)
    );

    function changeAssignee(value) {
        if (value === 'unassigned') setFilter('unassigned', 'true');
        else setFilter('assigneeUserId', value);
    }

    return (
        <>
            <div className={styles.toolbar}>
                <label className={styles.search}>
                    <Search strokeWidth={1.85} size={17} />
                    <input
                        placeholder="Search tasks"
                        aria-label="Search tasks"
                        maxLength={200}
                        value={search}
                        onChange={event => setFilter('search', event.target.value)}
                    />
                </label>
                {personal && (
                    <select
                        aria-label="Filter by team"
                        className={styles.smallSelect}
                        value={filters.teamId}
                        onChange={event => setFilter('teamId', event.target.value)}
                    >
                        <option value="">All teams</option>
                        {teams.map(team => (
                            <option key={team.teamId} value={team.teamId}>
                                {team.name}
                            </option>
                        ))}
                    </select>
                )}
                <select
                    aria-label="Filter by status"
                    className={styles.smallSelect}
                    value={filters.status}
                    onChange={event => setFilter('status', event.target.value)}
                >
                    <option value="">All statuses</option>
                    {statuses.map(status => (
                        <option key={status} value={status}>
                            {label(status)}
                        </option>
                    ))}
                </select>
                <select
                    aria-label="Filter by priority"
                    className={styles.smallSelect}
                    value={filters.priority}
                    onChange={event => setFilter('priority', event.target.value)}
                >
                    <option value="">All priorities</option>
                    {['HIGH', 'MEDIUM', 'LOW'].map(priority => (
                        <option key={priority} value={priority}>
                            {label(priority)}
                        </option>
                    ))}
                </select>
                {!personal && (
                    <select
                        aria-label="Filter by assignee"
                        className={styles.smallSelect}
                        value={filters.unassigned ? 'unassigned' : filters.assigneeUserId}
                        onChange={event => changeAssignee(event.target.value)}
                    >
                        <option value="">All assignees</option>
                        <option value="unassigned">Unassigned</option>
                        {members.map(member => (
                            <option key={member.userId} value={member.userId}>
                                {fullName(member)}
                            </option>
                        ))}
                    </select>
                )}
                <Button
                    variant={advanced ? 'primary' : 'secondary'}
                    small
                    onClick={() => setAdvanced(value => !value)}
                    aria-expanded={advanced}
                >
                    <Filter strokeWidth={1.85} size={15} /> Filters
                </Button>
                <Button variant="ghost" small onClick={clear}>
                    <X strokeWidth={1.85} size={15} /> Clear
                </Button>
            </div>
            {advanced && (
                <div className={taskStyles.advancedFilters}>
                    <label>
                        Overdue
                        <select
                            className={styles.smallSelect}
                            value={filters.overdue === undefined ? '' : String(filters.overdue)}
                            onChange={event => setFilter('overdue', event.target.value)}
                        >
                            <option value="">Any</option>
                            <option value="true">Overdue</option>
                            <option value="false">Not overdue</option>
                        </select>
                    </label>
                    <label>
                        Due from
                        <input
                            type="date"
                            className={styles.smallSelect}
                            value={params.get('dueFrom') || ''}
                            onChange={event => setFilter('dueFrom', event.target.value)}
                        />
                    </label>
                    <label>
                        Due to
                        <input
                            type="date"
                            className={styles.smallSelect}
                            value={params.get('dueTo') || ''}
                            onChange={event => setFilter('dueTo', event.target.value)}
                        />
                    </label>
                    <label>
                        Sort by
                        <select
                            className={styles.smallSelect}
                            value={filters.sortBy}
                            onChange={event => setFilter('sortBy', event.target.value)}
                        >
                            {['CREATED_AT', 'UPDATED_AT', 'DUE_AT', 'PRIORITY', 'TITLE', 'STATUS'].map(field => (
                                <option key={field} value={field}>
                                    {label(field)}
                                </option>
                            ))}
                        </select>
                    </label>
                    <Button
                        variant="secondary"
                        small
                        onClick={() => setFilter('direction', filters.direction === 'DESC' ? 'ASC' : 'DESC')}
                    >
                        <ArrowDownUp strokeWidth={1.85} size={15} />
                        {filters.direction === 'DESC' ? 'Descending' : 'Ascending'}
                    </Button>
                    <label>
                        Page size
                        <select
                            className={styles.smallSelect}
                            value={filters.size}
                            onChange={event => setFilter('size', event.target.value)}
                        >
                            {[10, 20, 50, 100].map(size => (
                                <option key={size}>{size}</option>
                            ))}
                        </select>
                    </label>
                </div>
            )}
        </>
    );
}
