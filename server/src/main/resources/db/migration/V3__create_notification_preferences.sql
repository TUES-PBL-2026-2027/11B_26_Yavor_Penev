CREATE TABLE notification_preferences (
    user_id UUID PRIMARY KEY,
    task_assignment_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    deadline_reminder_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_notification_preferences_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

INSERT INTO notification_preferences (user_id)
SELECT id FROM users;
