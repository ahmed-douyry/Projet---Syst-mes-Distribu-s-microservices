CREATE TABLE account_opening_decision (
 id UUID PRIMARY KEY, request_id UUID NOT NULL REFERENCES account_opening_request(id),
 actor_subject VARCHAR(128) NOT NULL, action VARCHAR(32) NOT NULL,
 old_status VARCHAR(16) NOT NULL, new_status VARCHAR(16) NOT NULL,
 reason VARCHAR(1000), correlation_id VARCHAR(128) NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE account_opening_request ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
CREATE INDEX ix_account_decision_request ON account_opening_decision(request_id, created_at);
CREATE TABLE business_outbox_event (
 id UUID PRIMARY KEY, event_type VARCHAR(80) NOT NULL, aggregate_id VARCHAR(128) NOT NULL,
 subject VARCHAR(128) NOT NULL, payload TEXT NOT NULL DEFAULT '{}', created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(), attempts INTEGER NOT NULL DEFAULT 0,
 published_at TIMESTAMPTZ, last_error VARCHAR(1000)
);
CREATE INDEX ix_outbox_pending ON business_outbox_event(next_attempt_at, created_at) WHERE published_at IS NULL;
