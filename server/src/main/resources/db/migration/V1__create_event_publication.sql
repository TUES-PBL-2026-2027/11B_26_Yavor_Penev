CREATE TABLE event_publication (
    id UUID PRIMARY KEY,
    listener_id TEXT NOT NULL,
    event_type TEXT NOT NULL,
    serialized_event TEXT NOT NULL,
    publication_date TIMESTAMPTZ NOT NULL,
    completion_date TIMESTAMPTZ,
    status TEXT,
    completion_attempts INTEGER NOT NULL,
    last_resubmission_date TIMESTAMPTZ
);

CREATE INDEX idx_event_publication_serialized_event
    ON event_publication USING HASH (serialized_event);

CREATE INDEX idx_event_publication_completion_date
    ON event_publication (completion_date);
