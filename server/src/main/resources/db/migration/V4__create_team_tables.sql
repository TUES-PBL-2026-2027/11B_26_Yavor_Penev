CREATE TABLE teams (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE team_members (
    team_id UUID NOT NULL,
    user_id UUID NOT NULL,
    role VARCHAR(10) NOT NULL DEFAULT 'MEMBER',
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (team_id, user_id),
    CONSTRAINT fk_team_members_team
        FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT fk_team_members_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_team_members_role CHECK (role IN ('OWNER', 'MANAGER', 'MEMBER'))
);

CREATE TABLE team_invitations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id UUID NOT NULL,
    invited_by_user_id UUID NOT NULL,
    invited_email VARCHAR(254) NOT NULL,
    token_hash CHAR(64) NOT NULL,
    status VARCHAR(12) NOT NULL DEFAULT 'PENDING',
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    responded_at TIMESTAMPTZ,
    CONSTRAINT uq_team_invitations_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_team_invitations_team
        FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT fk_team_invitations_user
        FOREIGN KEY (invited_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_team_invitations_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELED', 'EXPIRED'))
);

CREATE INDEX idx_team_members_user ON team_members(user_id);
CREATE UNIQUE INDEX uq_team_members_owner ON team_members(team_id) WHERE role = 'OWNER';
CREATE INDEX idx_team_invitations_team_status ON team_invitations(team_id, status);
CREATE INDEX idx_team_invitations_email_status ON team_invitations(LOWER(invited_email), status);
CREATE UNIQUE INDEX uq_team_invitations_pending_email ON team_invitations(team_id, LOWER(invited_email)) WHERE status = 'PENDING';
