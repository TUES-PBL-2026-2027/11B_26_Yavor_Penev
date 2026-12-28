import { useToast } from '../../hooks/useToast.js';
import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowRight, Plus, Search, Users } from 'lucide-react';
import { teamService } from '../../services/teamService.js';
import { formatDate } from '../../utils/format.js';
import PageHeader from '../../components/ui/PageHeader.jsx';
import Button from '../../components/ui/Button.jsx';
import Badge from '../../components/ui/Badge.jsx';
import Modal from '../../components/ui/Modal.jsx';
import TeamForm from '../../components/team/TeamForm.jsx';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/State.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from '../Page.module.css';

export default function TeamsPage() {
    const queryClient = useQueryClient();
    const notify = useToast();
    const navigate = useNavigate();
    const [params, setParams] = useSearchParams();
    const [search, setSearch] = useState('');
    const teams = useQuery({ queryKey: ['teams'], queryFn: ({ signal }) => teamService.list(signal) });
    const create = useMutation({
        mutationFn: teamService.create,
        onSuccess: team => {
            notify('Team created successfully.');
            queryClient.invalidateQueries({ queryKey: ['teams'] });
            navigate(`/teams/${team.teamId}`);
        }
    });
    const open = params.get('new') === '1';
    const close = () => {
        create.reset();
        setParams(previous => {
            const next = new URLSearchParams(previous);
            next.delete('new');
            return next;
        });
    };
    const show = () => {
        create.reset();
        setParams({ new: '1' });
    };
    const filtered = (teams.data || []).filter(team =>
        `${team.name} ${team.description || ''}`.toLowerCase().includes(search.trim().toLowerCase())
    );
    return (
        <>
            <PageHeader
                title="My teams"
                action={
                    <Button onClick={show}>
                        <Plus strokeWidth={1.85} size={19} /> New team
                    </Button>
                }
            />
            <div className={styles.stack}>
                <label className={styles.search}>
                    <Search strokeWidth={1.85} size={18} />
                    <input
                        placeholder="Search teams"
                        value={search}
                        onChange={event => setSearch(event.target.value)}
                        aria-label="Search teams"
                    />
                </label>
                {teams.isPending ? (
                    <LoadingState />
                ) : teams.isError ? (
                    <ErrorState error={teams.error} retry={teams.refetch} />
                ) : filtered.length === 0 ? (
                    <div className={ui.card}>
                        <EmptyState
                            icon={Users}
                            title={search ? 'No matching teams' : 'Create your first team'}
                            description={
                                search ? 'Try another search.' : 'Bring your tasks and team communication together.'
                            }
                            action={
                                search ? <Button variant="secondary" onClick={() => setSearch('')}>Clear search</Button> : (
                                    <Button onClick={show}>
                                        <Plus strokeWidth={1.85} size={17} /> New team
                                    </Button>
                                )
                            }
                        />
                    </div>
                ) : (
                    <div className={styles.teamGrid}>
                        {filtered.map(team => (
                            <Link
                                className={`${ui.card} ${styles.teamCard}`}
                                to={`/teams/${team.teamId}`}
                                key={team.teamId}
                            >
                                <div className={styles.teamCardHead}>
                                    <span className={styles.teamIcon}>{team.name.slice(0, 2).toUpperCase()}</span>
                                    <div className={styles.grow}>
                                        <h3>{team.name}</h3>
                                        <Badge value={team.role} />
                                    </div>
                                </div>
                                <p className={styles.teamDescription}>{team.description || 'No description'}</p>
                                <div className={styles.teamCardFooter}>
                                    <span>Created {formatDate(team.createdAt)}</span>
                                    <ArrowRight strokeWidth={1.85} size={18} />
                                </div>
                            </Link>
                        ))}
                    </div>
                )}
            </div>
            {open && (
                <Modal title="Create team" onClose={close} busy={create.isPending}>
                    <TeamForm onSubmit={create.mutate} onCancel={close} busy={create.isPending} error={create.error} />
                </Modal>
            )}
        </>
    );
}
