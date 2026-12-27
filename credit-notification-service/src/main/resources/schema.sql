CREATE TABLE IF NOT EXISTS credit_notification_delivery (
  event_id UUID PRIMARY KEY,
  reference VARCHAR(40) NOT NULL,
  subject VARCHAR(160) NOT NULL,
  decision VARCHAR(16) NOT NULL,
  message VARCHAR(200) NOT NULL,
  received_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_credit_notification_subject ON credit_notification_delivery(subject, received_at DESC);
