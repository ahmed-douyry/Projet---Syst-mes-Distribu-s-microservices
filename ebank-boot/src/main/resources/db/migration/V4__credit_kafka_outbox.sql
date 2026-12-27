CREATE TABLE IF NOT EXISTS credit_kafka_outbox (
  id UUID PRIMARY KEY,
  reference VARCHAR(40) NOT NULL,
  subject VARCHAR(160) NOT NULL,
  event_type VARCHAR(16) NOT NULL,
  status VARCHAR(16) NOT NULL,
  channel VARCHAR(16) NOT NULL,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  published_at TIMESTAMP WITH TIME ZONE,
  attempts INT NOT NULL DEFAULT 0,
  next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_credit_kafka_outbox_due ON credit_kafka_outbox(published_at, next_attempt_at);
