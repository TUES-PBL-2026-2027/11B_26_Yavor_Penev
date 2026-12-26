CREATE TABLE email_notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    task_id UUID,
    notification_type VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    due_at TIMESTAMPTZ,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at TIMESTAMPTZ,
    CONSTRAINT fk_email_notifications_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_email_notifications_task
        FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE,
    CONSTRAINT chk_email_notifications_type CHECK (notification_type IN (
        'EMAIL_VERIFICATION', 'PASSWORD_RESET', 'TEAM_INVITATION', 'TASK_ASSIGNMENT',
        'TASK_DEADLINE_CHANGED', 'UPCOMING_DEADLINE', 'OVERDUE_TASK'
    )),
    CONSTRAINT chk_email_notifications_status CHECK (status IN ('PENDING', 'SENT', 'FAILED', 'SKIPPED')),
    CONSTRAINT chk_email_notifications_attempts CHECK (attempt_count >= 0),
    CONSTRAINT chk_email_notifications_task CHECK (
        (notification_type IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET', 'TEAM_INVITATION') AND task_id IS NULL)
        OR (notification_type IN ('TASK_ASSIGNMENT', 'TASK_DEADLINE_CHANGED', 'UPCOMING_DEADLINE', 'OVERDUE_TASK') AND task_id IS NOT NULL)
    ),
    CONSTRAINT chk_email_notifications_reminder_deadline CHECK (
        notification_type NOT IN ('UPCOMING_DEADLINE', 'OVERDUE_TASK') OR due_at IS NOT NULL
    ),
    CONSTRAINT chk_email_notifications_sent_at CHECK ((status = 'SENT') = (sent_at IS NOT NULL))
);

CREATE INDEX idx_email_notifications_pending ON email_notifications(next_attempt_at, created_at, id)
    WHERE status = 'PENDING';

CREATE INDEX idx_email_notifications_user ON email_notifications(user_id);
CREATE INDEX idx_email_notifications_task ON email_notifications(task_id);

CREATE UNIQUE INDEX uq_email_notifications_reminder ON email_notifications(user_id, task_id, notification_type, due_at)
    WHERE notification_type IN ('UPCOMING_DEADLINE', 'OVERDUE_TASK');
