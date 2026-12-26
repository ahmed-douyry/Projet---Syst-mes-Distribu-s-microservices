CREATE TABLE customer_kyc_decision (
 id UUID PRIMARY KEY, customer_id BIGINT NOT NULL REFERENCES customer(id), actor_subject VARCHAR(128) NOT NULL,
 action VARCHAR(32) NOT NULL, old_status VARCHAR(16) NOT NULL, new_status VARCHAR(16) NOT NULL,
 reason VARCHAR(1000), correlation_id VARCHAR(128) NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_customer_kyc_decision_customer ON customer_kyc_decision(customer_id, created_at);
CREATE TABLE customer_outbox_event (
 id UUID PRIMARY KEY, event_type VARCHAR(80) NOT NULL, aggregate_id VARCHAR(128) NOT NULL,
 subject VARCHAR(128) NOT NULL, payload TEXT NOT NULL DEFAULT '{}', created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(), attempts INTEGER NOT NULL DEFAULT 0,
 published_at TIMESTAMPTZ, last_error VARCHAR(1000)
);
CREATE INDEX ix_customer_outbox_pending ON customer_outbox_event(next_attempt_at, created_at) WHERE published_at IS NULL;
