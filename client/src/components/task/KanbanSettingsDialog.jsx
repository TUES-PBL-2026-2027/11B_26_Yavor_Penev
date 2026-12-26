import { useToast } from '../../hooks/useToast.js';
import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { taskService } from '../../services/taskService.js';
import { label } from '../../utils/format.js';
import Modal from '../ui/Modal.jsx';
import Button from '../ui/Button.jsx';
import Alert from '../ui/Alert.jsx';
import ui from '../ui/ui.module.css';
import styles from './Task.module.css';

export default function KanbanSettingsDialog({ teamId, configuration, onClose }) {
    const queryClient = useQueryClient();
    const notify = useToast();
    const [selected, setSelected] = useState(configuration.enabledStatuses);
    const update = useMutation({
        mutationFn: statuses => taskService.configureKanban(teamId, statuses),
        onSuccess: data => {
            notify('Kanban configuration saved.');
            queryClient.setQueryData(['kanban', teamId], data);
            queryClient.invalidateQueries({ queryKey: ['tasks', teamId] });
            onClose();
        }
    });
    function toggle(status) {
        setSelected(previous => {
            const next = new Set(previous);
            if (next.has(status)) next.delete(status);
            else next.add(status);
            if (next.has('APPROVED')) next.add('IN_REVIEW');
            return configuration.availableStatuses.filter(item => next.has(item));
        });
    }
    return (
        <Modal title="Configure Kanban" onClose={onClose} busy={update.isPending}>
            <div className={ui.form}>
                <p>Choose the statuses available to this team. Move tasks out of a column before disabling it.</p>
                <Alert error={update.error} />
                <div className={styles.statusGrid}>
                    {configuration.availableStatuses.map(status => (
                        <label key={status} className={styles.statusOption}>
                            <span>
                                {label(status)}{' '}
                                {['TODO', 'DONE'].includes(status) && <small className={ui.hint}>Required</small>}
                            </span>
                            <input
                                type="checkbox"
                                checked={selected.includes(status)}
                                disabled={
                                    ['TODO', 'DONE'].includes(status) ||
                                    (status === 'IN_REVIEW' && selected.includes('APPROVED')) ||
                                    update.isPending
                                }
                                onChange={() => toggle(status)}
                            />
                        </label>
                    ))}
                </div>
                <span className={ui.hint}>Approval requires the In review column.</span>
                <div className={ui.formActions}>
                    <Button variant="secondary" onClick={onClose} disabled={update.isPending}>
                        Cancel
                    </Button>
                    <Button busy={update.isPending} onClick={() => update.mutate(selected)}>
                        Save configuration
                    </Button>
                </div>
            </div>
        </Modal>
    );
}
