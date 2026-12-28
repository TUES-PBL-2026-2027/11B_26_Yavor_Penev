import { useQuery } from '@tanstack/react-query';
import { Activity, ClipboardList, Mail, MessageCircle, RefreshCw, Users, UsersRound } from 'lucide-react';
import { adminService } from '../../services/adminService.js';
import { formatDateTime } from '../../utils/format.js';
import Button from '../../components/ui/Button.jsx';
import { ErrorState, LoadingState } from '../../components/ui/State.jsx';
import ui from '../../components/ui/ui.module.css';
import pageStyles from '../Page.module.css';
import styles from './AdminPage.module.css';

const numberFormat = new Intl.NumberFormat('en');

function formatNumber(value) {
    return numberFormat.format(value);
}

function formatBytes(bytes) {
    if (bytes < 0) return '—';
    const mib = bytes / 1024 ** 2;
    return mib >= 1024 ? `${(mib / 1024).toFixed(1)} GiB` : `${mib.toFixed(1)} MiB`;
}

function formatUptime(seconds) {
    const minutes = Math.floor(seconds / 60);
    const days = Math.floor(minutes / 1440);
    const hours = Math.floor((minutes % 1440) / 60);
    const remainder = minutes % 60;
    if (days) return `${days}d ${hours}h`;
    if (hours) return `${hours}h ${remainder}m`;
    return minutes ? `${minutes}m` : `${seconds}s`;
}

function MetricCard({ title, icon: Icon, value, valueLabel, details, children }) {
    return (
        <section className={`${ui.card} ${styles.metricCard}`}>
            <div className={styles.metricHeader}>
                <h3>{title}</h3>
                <span className={pageStyles.statIcon}><Icon strokeWidth={1.85} size={21} /></span>
            </div>
            <div className={styles.metricPrimary}>
                <strong>{value}</strong>
                <span>{valueLabel}</span>
            </div>
            <dl className={styles.metricDetails}>
                {details.map(({ label, value, urgent }) => (
                    <div key={label}>
                        <dt>{label}</dt>
                        <dd className={urgent ? styles.urgent : ''}>{value}</dd>
                    </div>
                ))}
            </dl>
            {children}
        </section>
    );
}

export default function AdminOverviewPage() {
    const metrics = useQuery({
        queryKey: ['admin', 'metrics'],
        queryFn: ({ signal }) => adminService.metrics(signal),
        refetchInterval: 30000,
        retry: false
    });

    const data = metrics.data;
    return (
        <div className={pageStyles.stack}>
            <div className={styles.sectionHeading}>
                <div>
                    <h2>System overview</h2>
                    {data && !metrics.isError && <p className={pageStyles.muted}>Updated {formatDateTime(data.generatedAt)}</p>}
                </div>
                <Button variant="secondary" busy={metrics.isFetching} onClick={() => metrics.refetch()}>
                    {!metrics.isFetching && <RefreshCw strokeWidth={1.85} size={17} />} Refresh
                </Button>
            </div>
            {metrics.isPending ? (
                <LoadingState text="Loading system metrics…" />
            ) : metrics.isError ? (
                <ErrorState error={metrics.error} retry={metrics.refetch} />
            ) : (
                <div className={styles.metricsGrid}>
                    <MetricCard
                        title="Users"
                        icon={Users}
                        value={formatNumber(data.users.totalUsers)}
                        valueLabel="Registered users"
                        details={[
                            { label: 'Active accounts', value: formatNumber(data.users.activeUsers) },
                            { label: 'Inactive accounts', value: formatNumber(data.users.inactiveUsers) },
                            { label: 'Verified accounts', value: formatNumber(data.users.verifiedUsers) },
                            { label: 'Administrators', value: formatNumber(data.users.administrators) },
                            { label: 'Active sessions', value: formatNumber(data.users.activeSessions) }
                        ]}
                    />
                    <MetricCard
                        title="Teams"
                        icon={UsersRound}
                        value={formatNumber(data.teams.totalTeams)}
                        valueLabel="Teams"
                        details={[{ label: 'Team memberships', value: formatNumber(data.teams.totalMemberships) }]}
                    />
                    <MetricCard
                        title="Tasks"
                        icon={ClipboardList}
                        value={formatNumber(data.tasks.totalTasks)}
                        valueLabel="Total tasks"
                        details={[
                            { label: 'Open', value: formatNumber(data.tasks.openTasks) },
                            { label: 'Completed', value: formatNumber(data.tasks.completedTasks) },
                            { label: 'Overdue', value: formatNumber(data.tasks.overdueTasks), urgent: data.tasks.overdueTasks > 0 }
                        ]}
                    />
                    <MetricCard
                        title="Chat"
                        icon={MessageCircle}
                        value={formatNumber(data.chat.totalMessages)}
                        valueLabel="Messages"
                        details={[{ label: 'Last 24 hours', value: formatNumber(data.chat.messagesLast24Hours) }]}
                    />
                    <MetricCard
                        title="Email notifications"
                        icon={Mail}
                        value={formatNumber(data.notifications.sent)}
                        valueLabel="Sent emails"
                        details={[
                            { label: 'Pending', value: formatNumber(data.notifications.pending) },
                            { label: 'Failed', value: formatNumber(data.notifications.failed), urgent: data.notifications.failed > 0 },
                            { label: 'Skipped', value: formatNumber(data.notifications.skipped) }
                        ]}
                    />
                    <MetricCard
                        title="Runtime"
                        icon={Activity}
                        value={formatUptime(data.system.uptimeSeconds)}
                        valueLabel="Application uptime"
                        details={[
                            { label: 'Heap used', value: formatBytes(data.system.heapUsedBytes) },
                            { label: 'Heap limit', value: formatBytes(data.system.heapMaxBytes) },
                            { label: 'Available processors', value: formatNumber(data.system.availableProcessors) }
                        ]}
                    >
                        {data.system.heapMaxBytes > 0 && (
                            <progress
                                className={styles.memoryProgress}
                                aria-label="JVM heap usage"
                                max={data.system.heapMaxBytes}
                                value={Math.min(data.system.heapUsedBytes, data.system.heapMaxBytes)}
                            />
                        )}
                    </MetricCard>
                </div>
            )}
        </div>
    );
}
