import { useToast } from '../../hooks/useToast.js';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { teamService } from '../../services/teamService.js';
import { taskService } from '../../services/taskService.js';
import Modal from '../ui/Modal.jsx';
import { LoadingState, ErrorState } from '../ui/State.jsx';
import TaskForm from './TaskForm.jsx';

export default function CreateTaskDialog({ teamId, onClose }) {
    const queryClient = useQueryClient();
    const notify = useToast();
    const members = useQuery({
        queryKey: ['members', teamId],
        queryFn: ({ signal }) => teamService.members(teamId, signal)
    });
    const create = useMutation({
        mutationFn: body => taskService.create(teamId, body),
        onSuccess: () => {
            notify('Task created successfully.');
            queryClient.invalidateQueries({ queryKey: ['tasks'] });
            onClose();
        }
    });
    return (
        <Modal title="Create task" wide onClose={onClose} busy={create.isPending}>
            {members.isPending ? (
                <LoadingState />
            ) : members.isError ? (
                <ErrorState error={members.error} retry={members.refetch} />
            ) : (
                <TaskForm
                    members={members.data}
                    onSubmit={create.mutate}
                    onCancel={onClose}
                    error={create.error}
                    busy={create.isPending}
                />
            )}
        </Modal>
    );
}
