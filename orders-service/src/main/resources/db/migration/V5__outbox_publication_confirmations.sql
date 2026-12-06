DROP INDEX IF EXISTS idx_outbox_unpublished;
DROP INDEX IF EXISTS idx_outbox_published;
ALTER TABLE outbox DROP COLUMN published_at;

CREATE TABLE outbox_publication_confirmations (
    event_id UUID PRIMARY KEY REFERENCES outbox(id),
    observed_at TIMESTAMP WITH TIME ZONE NOT NULL
);
