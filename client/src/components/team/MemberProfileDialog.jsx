import { useQuery } from '@tanstack/react-query';
import { teamService } from '../../services/teamService.js';
import { formatDate, fullName } from '../../utils/format.js';
import Avatar from '../ui/Avatar.jsx';
import Badge from '../ui/Badge.jsx';
import Modal from '../ui/Modal.jsx';
import { LoadingState, ErrorState } from '../ui/State.jsx';
import styles from '../../pages/Page.module.css';

export default function MemberProfileDialog({ teamId, userId, onClose }) {
    const member = useQuery({
        queryKey: ['member-profile', teamId, userId],
        queryFn: ({ signal }) => teamService.memberProfile(teamId, userId, signal)
    });
    return (
        <Modal title="Member profile" onClose={onClose}>
            {member.isPending ? (
                <LoadingState />
            ) : member.isError ? (
                <ErrorState error={member.error} retry={member.refetch} />
            ) : (
                <>
                    <div className={styles.profileHead}>
                        <Avatar name={fullName(member.data)} url={member.data.avatarUrl} large />
                        <div>
                            <h2>{fullName(member.data)}</h2>
                            <p className={styles.muted}>{member.data.email}</p>
                            <div className={styles.row}>
                                <Badge value={member.data.role} />
                                {!member.data.active && <Badge value="REJECTED">Inactive</Badge>}
                            </div>
                        </div>
                    </div>
                    <dl className={styles.meta}>
                        <div>
                            <dt>Joined the team</dt>
                            <dd>{formatDate(member.data.joinedAt)}</dd>
                        </div>
                        <div>
                            <dt>Team role</dt>
                            <dd>
                                <Badge value={member.data.role} />
                            </dd>
                        </div>
                    </dl>
                </>
            )}
        </Modal>
    );
}
