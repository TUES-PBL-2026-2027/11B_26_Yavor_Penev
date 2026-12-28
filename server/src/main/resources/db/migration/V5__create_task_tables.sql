CREATE TABLE team_task_statuses (
    team_id UUID NOT NULL,
    status VARCHAR(16) NOT NULL,
    PRIMARY KEY (team_id, status),
    CONSTRAINT fk_team_task_statuses_team
        FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT chk_team_task_statuses_status
        CHECK (status IN ('TODO', 'IN_PROGRESS', 'IN_TESTS', 'IN_REVIEW', 'APPROVED', 'DONE'))
);

INSERT INTO team_task_statuses (team_id, status)
SELECT t.id, s.status
FROM teams t
CROSS JOIN (VALUES ('TODO'), ('IN_PROGRESS'), ('DONE')) AS s(status);

CREATE TABLE tasks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id UUID NOT NULL,
    created_by_user_id UUID NOT NULL,
    assignee_user_id UUID,
    title VARCHAR(160) NOT NULL,
    description TEXT,
    status VARCHAR(16) NOT NULL DEFAULT 'TODO',
    priority VARCHAR(8) NOT NULL DEFAULT 'MEDIUM',
    due_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_tasks_team
        FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT fk_tasks_creator
        FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_tasks_assignee
        FOREIGN KEY (team_id, assignee_user_id) REFERENCES team_members(team_id, user_id)
        ON DELETE NO ACTION DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT fk_tasks_status
        FOREIGN KEY (team_id, status) REFERENCES team_task_statuses(team_id, status)
        ON DELETE NO ACTION DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT chk_tasks_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH'))
);

CREATE INDEX idx_tasks_team_status ON tasks(team_id, status);
CREATE INDEX idx_tasks_team_assignee ON tasks(team_id, assignee_user_id);
CREATE INDEX idx_tasks_assignee_due ON tasks(assignee_user_id, due_at);
CREATE INDEX idx_tasks_due ON tasks(due_at);
